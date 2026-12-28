import { Component, ElementRef, inject, input, output, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { firstValueFrom } from 'rxjs';
import { toApiError } from '../core/api-error';
import { Reference } from '../core/models';
import { References } from '../core/references';
import { FieldError } from '../shared/field-error';
import { applyServerErrors, focusFirstError, notBlank, textOrNull, webUrl } from '../shared/forms';
import { Modal } from '../shared/modal';
import { Option } from '../shared/search-select';

/** Ajout rapide d'un organisme pendant la saisie d'un avis. */
@Component({
  selector: 'app-organization-dialog',
  imports: [FieldError, Modal, ReactiveFormsModule],
  template: `
    <app-modal heading="Nouvel organisme" (closed)="closed.emit()">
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
          <label for="org-websiteUrl">Site web (facultatif)</label
          ><input
            id="org-websiteUrl"
            type="url"
            formControlName="websiteUrl"
            aria-describedby="org-websiteUrl-error"
            [attr.aria-invalid]="fields.websiteUrl.touched && fields.websiteUrl.invalid"
          /><app-field-error id="org-websiteUrl-error" [control]="fields.websiteUrl" />
        </div>
        @if (error(); as message) {
          <p class="alert" role="alert">{{ message }}</p>
        }
        <div class="buttons">
          <button type="submit" class="button primary" [disabled]="pending()">Ajouter</button>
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
  `,
})
export class OrganizationDialog {
  readonly countries = input.required<Reference[]>();
  readonly created = output<Option>();
  readonly closed = output<void>();

  private readonly references = inject(References);
  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef).nativeElement;

  protected readonly form = inject(FormBuilder).nonNullable.group({
    name: ['', [notBlank, Validators.maxLength(200)]],
    acronym: ['', Validators.maxLength(30)],
    websiteUrl: ['', [webUrl, Validators.maxLength(500)]],
    countryId: [null as string | null],
  });
  protected readonly fields = this.form.controls;
  protected readonly pending = signal(false);
  protected readonly error = signal<string | null>(null);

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
      this.created.emit(
        await firstValueFrom(
          this.references.createOrganization({
            name: value.name.trim(),
            acronym: textOrNull(value.acronym),
            countryId: value.countryId,
            websiteUrl: textOrNull(value.websiteUrl),
            active: true,
          }),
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
