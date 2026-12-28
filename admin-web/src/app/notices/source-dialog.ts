import { Component, ElementRef, inject, input, output, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { firstValueFrom } from 'rxjs';
import { toApiError } from '../core/api-error';
import { Reference } from '../core/models';
import { References } from '../core/references';
import { FieldError } from '../shared/field-error';
import { applyServerErrors, focusFirstError, notBlank, webUrl } from '../shared/forms';
import { Modal } from '../shared/modal';
import { Option } from '../shared/search-select';

/** Ajout rapide d'une source pendant la saisie d'un avis. */
@Component({
  selector: 'app-source-dialog',
  imports: [FieldError, Modal, ReactiveFormsModule],
  template: `
    <app-modal heading="Nouvelle source" (closed)="closed.emit()">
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
export class SourceDialog {
  readonly countries = input.required<Reference[]>();
  readonly created = output<Option>();
  readonly closed = output<void>();

  private readonly references = inject(References);
  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef).nativeElement;

  protected readonly form = inject(FormBuilder).nonNullable.group({
    name: ['', [notBlank, Validators.maxLength(200)]],
    url: ['', [notBlank, webUrl, Validators.maxLength(500)]],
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
          this.references.createSource({
            name: value.name.trim(),
            url: value.url.trim(),
            countryId: value.countryId,
            organizationId: null,
            /* L'autorisation de collecte se décide à part, source par source. */ collectionAuthorized: false,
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
