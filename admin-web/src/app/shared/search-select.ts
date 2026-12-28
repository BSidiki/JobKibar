import {
  Component,
  DestroyRef,
  ElementRef,
  computed,
  forwardRef,
  inject,
  input,
  signal,
  viewChild,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ControlValueAccessor, NG_VALUE_ACCESSOR } from '@angular/forms';
import { Observable, Subject, catchError, map, of, switchMap, tap, timer } from 'rxjs';

export interface Option {
  id: string;
  label: string;
  detail?: string;
}

const DEBOUNCE_MS = 250;

/** Champ de recherche avec suggestions du serveur (motif ARIA « combobox »). Sa valeur est une Option. */
@Component({
  selector: 'app-search-select',
  providers: [
    { provide: NG_VALUE_ACCESSOR, useExisting: forwardRef(() => SearchSelect), multi: true },
  ],
  template: `
    <input
      #field
      type="text"
      role="combobox"
      autocomplete="off"
      aria-autocomplete="list"
      [id]="inputId()"
      [attr.aria-expanded]="open()"
      [attr.aria-controls]="inputId() + '-options'"
      [attr.aria-activedescendant]="activeId()"
      [attr.aria-describedby]="describedBy()"
      [attr.aria-invalid]="invalid() || null"
      [placeholder]="placeholder()"
      [disabled]="disabled()"
      [value]="text()"
      (input)="onInput(field.value)"
      (click)="show()"
      (keydown)="onKeydown($event)"
      (blur)="onBlur()"
    />
    <div class="panel" [hidden]="!open()">
      <ul role="listbox" [id]="inputId() + '-options'" [attr.aria-label]="label()">
        @for (option of options(); track option.id; let i = $index) {
          <li
            role="option"
            [id]="inputId() + '-option-' + i"
            [attr.aria-selected]="i === active()"
            [class.active]="i === active()"
            (mousedown)="$event.preventDefault()"
            (click)="choose(option)"
          >
            {{ option.label }}
            @if (option.detail) {
              <small>{{ option.detail }}</small>
            }
          </li>
        }
      </ul>
      @if (hint(); as text) {
        <p role="status">{{ text }}</p>
      }
    </div>
  `,
  styles: `
    :host {
      display: block;
      position: relative;
    }
    .panel {
      position: absolute;
      z-index: 10;
      inset-inline: 0;
      top: calc(100% + 4px);
      max-height: 18rem;
      overflow-y: auto;
      background: var(--surface);
      border: 1px solid var(--line-strong);
      border-radius: var(--radius);
      box-shadow: 0 8px 24px rgb(20 35 30 / 14%);
    }
    ul {
      list-style: none;
      margin: 0;
      padding: 0;
    }
    li {
      padding: 0.5rem 0.75rem;
      cursor: pointer;
      overflow-wrap: anywhere;
    }
    li:hover,
    li.active {
      background: var(--primary-soft);
    }
    small {
      display: block;
      color: var(--muted);
    }
    p {
      margin: 0;
      padding: 0.6rem 0.75rem;
      color: var(--muted);
    }
  `,
})
export class SearchSelect implements ControlValueAccessor {
  readonly inputId = input.required<string>();
  readonly label = input.required<string>();
  readonly search = input.required<(q: string) => Observable<Option[]>>();
  readonly placeholder = input('');
  readonly describedBy = input<string | null>(null);
  readonly invalid = input(false);

  protected readonly field = viewChild.required<ElementRef<HTMLInputElement>>('field');
  protected readonly text = signal('');
  protected readonly open = signal(false);
  protected readonly options = signal<Option[]>([]);
  protected readonly active = signal(-1);
  protected readonly disabled = signal(false);
  private readonly state = signal<'idle' | 'loading' | 'failed'>('idle');

  protected readonly activeId = computed(() =>
    this.open() && this.active() >= 0 ? `${this.inputId()}-option-${this.active()}` : null,
  );
  protected readonly hint = computed(() => {
    switch (this.state()) {
      case 'loading':
        return this.options().length ? null : 'Recherche…';
      case 'failed':
        return 'La recherche a échoué. Modifiez le texte pour réessayer.';
      default:
        return this.options().length ? null : 'Aucun résultat.';
    }
  });

  private selected: Option | null = null;
  private readonly queries = new Subject<{ q: string; delay: number }>();
  private onChange: (value: Option | null) => void = () => undefined;
  private onTouched: () => void = () => undefined;

  constructor() {
    this.queries
      .pipe(
        tap(() => this.state.set('loading')),
        switchMap(({ q, delay }) =>
          timer(delay).pipe(
            switchMap(() => this.search()(q)),
            map((options) => ({ options, failed: false })),
            catchError(() => of({ options: [] as Option[], failed: true })),
          ),
        ),
        takeUntilDestroyed(inject(DestroyRef)),
      )
      .subscribe(({ options, failed }) => {
        this.options.set(options);
        this.active.set(-1);
        this.state.set(failed ? 'failed' : 'idle');
      });
  }

  writeValue(value: Option | null): void {
    this.selected = value;
    this.text.set(value?.label ?? '');
    this.open.set(false);
  }

  registerOnChange(fn: (value: Option | null) => void): void {
    this.onChange = fn;
  }

  registerOnTouched(fn: () => void): void {
    this.onTouched = fn;
  }

  setDisabledState(disabled: boolean): void {
    this.disabled.set(disabled);
  }

  protected show(): void {
    if (!this.open()) {
      // Un choix déjà fait n'est pas un filtre : proposer toute la liste.
      this.query(this.selected ? '' : this.text(), 0);
    }
  }

  protected onInput(text: string): void {
    this.text.set(text);
    // Un texte libre n'est pas un choix : la valeur reste vide jusqu'à la sélection.
    this.select(null);
    this.query(text, DEBOUNCE_MS);
  }

  protected choose(option: Option): void {
    this.text.set(option.label);
    this.select(option);
    this.open.set(false);
  }

  protected onBlur(): void {
    this.open.set(false);
    if (!this.selected) {
      this.text.set('');
    }
    this.onTouched();
  }

  protected onKeydown(event: KeyboardEvent): void {
    switch (event.key) {
      case 'ArrowDown':
      case 'ArrowUp':
        event.preventDefault();
        if (this.open()) {
          this.move(event.key === 'ArrowDown' ? 1 : -1);
        } else {
          this.show();
        }
        break;
      case 'Enter':
        if (this.open()) {
          // Ne pas envoyer le formulaire pendant une recherche.
          event.preventDefault();
          const option = this.options()[this.active()];
          if (option) {
            this.choose(option);
          }
        }
        break;
      case 'Escape':
        if (this.open()) {
          // Fermer la liste, pas la fenêtre de dialogue qui la contient.
          event.preventDefault();
          this.open.set(false);
        }
        break;
    }
  }

  private move(step: number): void {
    const count = this.options().length;
    if (count) {
      const from = this.active() < 0 && step < 0 ? 0 : this.active();
      this.active.set((from + step + count) % count);
      document.getElementById(this.activeId() ?? '')?.scrollIntoView({ block: 'nearest' });
    }
  }

  private query(q: string, delay: number): void {
    this.open.set(true);
    this.queries.next({ q: q.trim(), delay });
  }

  private select(option: Option | null): void {
    if (this.selected?.id !== option?.id) {
      this.selected = option;
      this.onChange(option);
    }
  }
}
