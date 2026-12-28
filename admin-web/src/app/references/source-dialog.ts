import {
  Component,
  ElementRef,
  OnInit,
  booleanAttribute,
  computed,
  inject,
  input,
  output,
  signal,
} from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { firstValueFrom } from 'rxjs';
import { toApiError } from '../core/api-error';
import { Source } from '../core/models';
import { References, selectable } from '../core/references';
import { FieldError } from '../shared/field-error';
import { applyServerErrors, focusFirstError, notBlank, webUrl } from '../shared/forms';
import { Modal } from '../shared/modal';
import { Option, SearchSelect } from '../shared/search-select';

/** Ajout d'une source, ou modification si `source` est donnée. */
@Component({
  selector: 'app-source-dialog',
  imports: [FieldError, Modal, ReactiveFormsModule, SearchSelect],
  template: `
    <app-modal
      [heading]="source() ? 'Modifier la source' : 'Nouvelle source'"
      (closed)="closed.emit()"
    >
      <form class="dialog-form" [formGroup]="form" (ngSubmit)="save()" novalidate>
        <div class="field">
          <label for="source-name">Nom</label
          ><input
            id="source-name"
            type="text"
            formControlName="name"
            aria-describedby="source-name-hint source-name-error"
            [attr.aria-invalid]="fields.name.touched && fields.name.invalid"
          />
          <p class="hint" id="source-name-hint">
            Par exemple le site ou le journal qui publie les avis.
          </p>
          <app-field-error id="source-name-error" [control]="fields.name" />
        </div>
        <div class="field">
          <label for="source-url">Adresse du site</label
          ><input
            id="source-url"
            type="url"
            formControlName="url"
            aria-describedby="source-url-error"
            [attr.aria-invalid]="fields.url.touched && fields.url.invalid"
          /><app-field-error id="source-url-error" [control]="fields.url" />
        </div>
        <div class="field">
          <label for="source-countryId">Pays</label
          ><select id="source-countryId" formControlName="countryId">
            <option [ngValue]="null">Plusieurs pays</option>
            @for (item of countries(); track item.id) {
              <option [ngValue]="item.id">{{ item.nameFr }}</option>
            }</select
          ><app-field-error [control]="fields.countryId" />
        </div>
        @if (!quick()) {
          <div class="field">
            <label for="source-organizationId">Organisme éditeur (facultatif)</label
            ><app-search-select
              inputId="source-organizationId"
              label="Organisme éditeur"
              formControlName="organizationId"
              placeholder="Rechercher un organisme"
              [search]="searchOrganizations"
              describedBy="source-organizationId-error"
              [invalid]="fields.organizationId.touched && fields.organizationId.invalid"
            /><app-field-error id="source-organizationId-error" [control]="fields.organizationId" />
          </div>
          <div class="field">
            <label class="check"
              ><input
                id="source-collectionAuthorized"
                type="checkbox"
                formControlName="collectionAuthorized"
                aria-describedby="source-collectionAuthorized-hint"
              />
              Collecte assistée autorisée</label
            >
            <p class="hint" id="source-collectionAuthorized-hint">
              À cocher seulement si l'utilisation de cette source a été autorisée.
            </p>
          </div>
        }
        @if (source()) {
          <p class="hint">Les avis déjà saisis ou publiés afficheront aussi le nouveau nom.</p>
        }
        @if (error(); as message) {
          <p class="alert" role="alert">{{ message }}</p>
        }
        <div class="buttons">
          <button type="submit" class="button primary" [disabled]="pending()">
            {{ source() ? 'Enregistrer' : 'Ajouter' }}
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
    form > .hint {
      margin: 0;
      color: var(--muted);
      font-size: 0.875rem;
    }
    .check {
      display: flex;
      align-items: center;
      gap: 0.6rem;
    }
    .check input {
      width: 1.15rem;
      min-height: 1.15rem;
      margin: 0;
      accent-color: var(--primary);
    }
  `,
})
export class SourceDialog implements OnInit {
  readonly source = input<Source>();
  /** Pendant la saisie d'un avis : seulement l'essentiel, sans autorisation de collecte. */
  readonly quick = input(false, { transform: booleanAttribute });
  readonly saved = output<Source>();
  readonly closed = output<void>();

  private readonly references = inject(References);
  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef).nativeElement;

  protected readonly form = inject(FormBuilder).nonNullable.group({
    name: ['', [notBlank, Validators.maxLength(200)]],
    url: ['', [notBlank, webUrl, Validators.maxLength(500)]],
    countryId: [null as string | null],
    organizationId: [null as Option | null],
    collectionAuthorized: [false],
  });
  protected readonly fields = this.form.controls;
  protected readonly countries = computed(() =>
    selectable(this.references.countries(), this.source()?.countryId),
  );
  protected readonly searchOrganizations = (q: string) => this.references.searchOrganizations(q);
  protected readonly pending = signal(false);
  protected readonly error = signal<string | null>(null);

  ngOnInit(): void {
    const source = this.source();
    if (source) {
      const { name, url, countryId, organizationId, organizationName } = source;
      this.form.reset({
        name,
        url,
        countryId,
        organizationId: organizationId
          ? { id: organizationId, label: organizationName ?? '' }
          : null,
        collectionAuthorized: source.collectionAuthorized,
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
    const current = this.source();
    this.pending.set(true);
    try {
      this.saved.emit(
        await firstValueFrom(
          this.references.saveSource(
            {
              name: value.name.trim(),
              url: value.url.trim(),
              countryId: value.countryId,
              organizationId: value.organizationId?.id ?? null,
              collectionAuthorized: value.collectionAuthorized,
              active: current?.active ?? true,
            },
            current?.id,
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
