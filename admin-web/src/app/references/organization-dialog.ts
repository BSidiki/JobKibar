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
import { toApiError } from '../core/api-error';
import { ORGANIZATION_SECTORS, Organization, OrganizationSector } from '../core/models';
import { References, selectable } from '../core/references';
import { FieldError } from '../shared/field-error';
import { applyServerErrors, focusFirstError, notBlank, textOrNull, webUrl } from '../shared/forms';
import { Modal } from '../shared/modal';
import { SECTOR_LABELS } from './labels';

/** Ajout d'un organisme, ou modification si `organization` est donné. */
@Component({
  selector: 'app-organization-dialog',
  imports: [FieldError, Modal, ReactiveFormsModule],
  template: `
    <app-modal
      [heading]="organization() ? 'Modifier l’organisme' : 'Nouvel organisme'"
      (closed)="closed.emit()"
    >
      <form class="dialog-form" [formGroup]="form" (ngSubmit)="save()" novalidate>
        <div class="field">
          <label for="org-name">Nom</label
          ><input
            id="org-name"
            type="text"
            formControlName="name"
            aria-describedby="org-name-error"
            [attr.aria-invalid]="fields.name.touched && fields.name.invalid"
          /><app-field-error id="org-name-error" [control]="fields.name" />
        </div>
        <div class="field">
          <label for="org-acronym">Sigle (facultatif)</label
          ><input
            id="org-acronym"
            type="text"
            formControlName="acronym"
            aria-describedby="org-acronym-error"
            [attr.aria-invalid]="fields.acronym.touched && fields.acronym.invalid"
          /><app-field-error id="org-acronym-error" [control]="fields.acronym" />
        </div>
        <div class="field">
          <label for="org-countryId">Pays</label
          ><select id="org-countryId" formControlName="countryId">
            <option [ngValue]="null">Régional ou international</option>
            @for (item of countries(); track item.id) {
              <option [ngValue]="item.id">{{ item.nameFr }}</option>
            }</select
          ><app-field-error [control]="fields.countryId" />
        </div>
        <div class="field">
          <label for="org-sector">Secteur d’activité</label
          ><select id="org-sector" formControlName="sector">
            <option [ngValue]="null">Non renseigné</option>
            @for (sector of sectors; track sector) {
              <option [ngValue]="sector">{{ sectorLabels[sector] }}</option>
            }</select
          ><app-field-error [control]="fields.sector" />
          <p class="hint">
            Sans secteur, ses avis n’apparaissent pas quand un candidat filtre par secteur.
          </p>
        </div>
        <div class="field">
          <label for="org-websiteUrl">Site web (facultatif)</label
          ><input
            id="org-websiteUrl"
            type="url"
            formControlName="websiteUrl"
            aria-describedby="org-websiteUrl-error"
            [attr.aria-invalid]="fields.websiteUrl.touched && fields.websiteUrl.invalid"
          /><app-field-error id="org-websiteUrl-error" [control]="fields.websiteUrl" />
        </div>
        @if (organization()) {
          <p class="hint">Les avis déjà saisis ou publiés afficheront aussi ces corrections.</p>
        }
        @if (error(); as message) {
          <p class="alert" role="alert">{{ message }}</p>
        }
        <div class="buttons">
          <button type="submit" class="button primary" [disabled]="pending()">
            {{ organization() ? 'Enregistrer' : 'Ajouter' }}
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
export class OrganizationDialog implements OnInit {
  readonly organization = input<Organization>();
  readonly saved = output<Organization>();
  readonly closed = output<void>();

  private readonly references = inject(References);
  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef).nativeElement;

  protected readonly form = inject(FormBuilder).nonNullable.group({
    name: ['', [notBlank, Validators.maxLength(200)]],
    acronym: ['', Validators.maxLength(30)],
    websiteUrl: ['', [webUrl, Validators.maxLength(500)]],
    countryId: [null as string | null],
    sector: [null as OrganizationSector | null],
  });
  protected readonly fields = this.form.controls;
  protected readonly countries = computed(() =>
    selectable(this.references.countries(), this.organization()?.countryId),
  );
  protected readonly sectors = ORGANIZATION_SECTORS;
  protected readonly sectorLabels = SECTOR_LABELS;
  protected readonly pending = signal(false);
  protected readonly error = signal<string | null>(null);

  ngOnInit(): void {
    const organization = this.organization();
    if (organization) {
      this.form.reset({
        name: organization.name,
        acronym: organization.acronym ?? '',
        websiteUrl: organization.websiteUrl ?? '',
        countryId: organization.countryId,
        sector: organization.sector,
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
    const current = this.organization();
    this.pending.set(true);
    try {
      this.saved.emit(
        await firstValueFrom(
          this.references.saveOrganization(
            {
              name: value.name.trim(),
              acronym: textOrNull(value.acronym),
              countryId: value.countryId,
              websiteUrl: textOrNull(value.websiteUrl),
              sector: value.sector,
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
