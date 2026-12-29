import {
  Component,
  ElementRef,
  OnInit,
  computed,
  inject,
  input,
  output,
  signal,
} from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { firstValueFrom } from 'rxjs';
import { KIND_LABELS } from '../commercial/labels';
import { toApiError } from '../core/api-error';
import { Campaigns } from '../core/campaigns';
import { ADVERTISER_KINDS, Advertiser, AdvertiserKind } from '../core/models';
import { FieldError } from '../shared/field-error';
import { applyServerErrors, focusFirstError, notBlank, textOrNull } from '../shared/forms';
import { Modal } from '../shared/modal';

/** Ajout d'un annonceur, ou modification si `advertiser` est donné. */
@Component({
  selector: 'app-advertiser-dialog',
  imports: [FieldError, Modal, ReactiveFormsModule],
  template: `
    <app-modal
      [heading]="advertiser() ? 'Modifier l’annonceur' : 'Nouvel annonceur'"
      (closed)="closed.emit()"
    >
      <form class="dialog-form" [formGroup]="form" (ngSubmit)="save()" novalidate>
        @for (field of layout; track field.name) {
          <div class="field">
            <label [for]="'advertiser-' + field.name">{{ field.label }}</label>
            <input
              [id]="'advertiser-' + field.name"
              [type]="field.type"
              [formControlName]="field.name"
              [attr.aria-describedby]="'advertiser-' + field.name + '-error'"
              [attr.aria-invalid]="fields[field.name].touched && fields[field.name].invalid"
            />
            <app-field-error
              [id]="'advertiser-' + field.name + '-error'"
              [control]="fields[field.name]"
            />
          </div>
        }
        <div class="field">
          <label for="advertiser-kind">Type (facultatif)</label>
          <select id="advertiser-kind" formControlName="kind">
            <option value="">Non renseigné</option>
            @for (kind of kinds; track kind.value) {
              <option [value]="kind.value">{{ kind.label }}</option>
            }
          </select>
        </div>
        <div class="field">
          <label for="advertiser-countryCode">Pays (facultatif)</label>
          <select id="advertiser-countryCode" formControlName="countryCode">
            <option value="">Non renseigné</option>
            @for (country of countries(); track country.code) {
              <option [value]="country.code">{{ country.nameFr }}</option>
            }
          </select>
        </div>
        <p class="hint">Seul le nom est montré dans l'application, avec chaque publicité.</p>
        @if (error(); as message) {
          <p class="alert" role="alert">{{ message }}</p>
        }
        <div class="buttons">
          <button type="submit" class="button primary" [disabled]="pending()">
            {{ advertiser() ? 'Enregistrer' : 'Ajouter' }}
          </button>
          <button type="button" class="button quiet" (click)="closed.emit()">Annuler</button>
        </div>
      </form>
    </app-modal>
  `,
  styles: `
    form {
      display: grid;
      gap: 1rem;
    }
    .hint {
      margin: 0;
      color: var(--muted);
      font-size: 0.875rem;
    }
  `,
})
export class AdvertiserDialog implements OnInit {
  readonly advertiser = input<Advertiser>();
  readonly saved = output<Advertiser>();
  readonly closed = output<void>();

  private readonly campaigns = inject(Campaigns);
  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef).nativeElement;

  protected readonly layout = [
    { name: 'name', label: 'Nom', type: 'text' },
    { name: 'contactName', label: 'Personne à contacter (facultatif)', type: 'text' },
    { name: 'contactPhone', label: 'Téléphone (facultatif)', type: 'tel' },
    { name: 'contactEmail', label: 'Adresse e-mail (facultatif)', type: 'email' },
  ] as const;
  protected readonly kinds = ADVERTISER_KINDS.map((value) => ({
    value,
    label: KIND_LABELS[value],
  }));
  /** Le pays déjà choisi reste proposé, même désactivé depuis. */
  protected readonly countries = computed(() => {
    const known = this.campaigns.countries();
    const current = this.advertiser()?.countryCode;
    return !current || known.some(({ code }) => code === current)
      ? known
      : [...known, { code: current, nameFr: current }];
  });
  protected readonly form = inject(FormBuilder).nonNullable.group({
    name: ['', [notBlank, Validators.maxLength(100)]],
    contactName: ['', Validators.maxLength(150)],
    contactPhone: ['', Validators.maxLength(40)],
    contactEmail: ['', [Validators.email, Validators.maxLength(254)]],
    kind: ['' as AdvertiserKind | ''],
    countryCode: '',
  });
  protected readonly fields = this.form.controls;
  protected readonly pending = signal(false);
  protected readonly error = signal<string | null>(null);

  ngOnInit(): void {
    const advertiser = this.advertiser();
    if (advertiser) {
      this.form.reset({
        name: advertiser.name,
        contactName: advertiser.contactName ?? '',
        contactPhone: advertiser.contactPhone ?? '',
        contactEmail: advertiser.contactEmail ?? '',
        kind: advertiser.kind ?? '',
        countryCode: advertiser.countryCode ?? '',
      });
    }
  }

  protected async save(): Promise<void> {
    if (this.pending()) {
      return;
    }
    this.error.set(null);
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      focusFirstError(this.host);
      return;
    }
    const value = this.form.getRawValue();
    this.pending.set(true);
    try {
      this.saved.emit(
        await firstValueFrom(
          this.campaigns.saveAdvertiser(
            {
              name: value.name.trim(),
              contactName: textOrNull(value.contactName),
              contactPhone: textOrNull(value.contactPhone),
              contactEmail: textOrNull(value.contactEmail),
              kind: value.kind || null,
              countryCode: value.countryCode || null,
            },
            this.advertiser()?.id,
          ),
        ),
      );
    } catch (error) {
      const { message, fields } = toApiError(error);
      this.error.set([message, ...applyServerErrors(this.form, fields)].join(' '));
      focusFirstError(this.host);
    } finally {
      this.pending.set(false);
    }
  }
}
