import { Component, ElementRef, OnInit, inject, input, output, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { firstValueFrom } from 'rxjs';
import { toApiError } from '../core/api-error';
import { Reference } from '../core/models';
import { References } from '../core/references';
import { FieldError } from '../shared/field-error';
import { applyServerErrors, focusFirstError, notBlank } from '../shared/forms';
import { Modal } from '../shared/modal';

/** Ajout d'une catégorie, ou modification si `category` est donnée. */
@Component({
  selector: 'app-category-dialog',
  imports: [FieldError, Modal, ReactiveFormsModule],
  template: `
    <app-modal
      [heading]="category() ? 'Modifier la catégorie' : 'Nouvelle catégorie'"
      (closed)="closed.emit()"
    >
      <form [formGroup]="form" (ngSubmit)="save()" novalidate>
        <div class="field">
          <label for="category-nameFr">Nom français</label>
          <input
            id="category-nameFr"
            type="text"
            formControlName="nameFr"
            aria-describedby="category-nameFr-error"
            [attr.aria-invalid]="fields.nameFr.touched && fields.nameFr.invalid"
          />
          <app-field-error id="category-nameFr-error" [control]="fields.nameFr" />
        </div>
        <div class="field">
          <label for="category-nameEn">Nom anglais</label>
          <input
            id="category-nameEn"
            type="text"
            formControlName="nameEn"
            aria-describedby="category-nameEn-error"
            [attr.aria-invalid]="fields.nameEn.touched && fields.nameEn.invalid"
          />
          <app-field-error id="category-nameEn-error" [control]="fields.nameEn" />
        </div>
        @if (category()) {
          <p class="hint">Les avis déjà publiés afficheront aussi le nouveau nom.</p>
        }
        @if (error(); as message) {
          <p class="alert" role="alert">{{ message }}</p>
        }
        <div class="buttons">
          <button type="submit" class="button primary" [disabled]="pending()">
            {{ category() ? 'Enregistrer' : 'Ajouter' }}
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
export class CategoryDialog implements OnInit {
  readonly category = input<Reference>();
  readonly saved = output<Reference>();
  readonly closed = output<void>();

  private readonly references = inject(References);
  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef).nativeElement;

  protected readonly form = inject(FormBuilder).nonNullable.group({
    nameFr: ['', [notBlank, Validators.maxLength(150)]],
    nameEn: ['', [notBlank, Validators.maxLength(150)]],
  });
  protected readonly fields = this.form.controls;
  protected readonly pending = signal(false);
  protected readonly error = signal<string | null>(null);

  ngOnInit(): void {
    const category = this.category();
    if (category) {
      this.form.reset({ nameFr: category.nameFr, nameEn: category.nameEn });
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
    const { nameFr, nameEn } = this.form.getRawValue();
    const current = this.category();
    this.pending.set(true);
    try {
      const request = {
        code: current?.code ?? codeFrom(nameFr),
        nameFr: nameFr.trim(),
        nameEn: nameEn.trim(),
        active: current?.active ?? true,
      };
      this.saved.emit(await firstValueFrom(this.references.saveCategory(request, current?.id)));
    } catch (error) {
      const { message, fields } = toApiError(error);
      this.error.set([message, ...applyServerErrors(this.form, fields)].join(' '));
      focusFirstError(this.host);
    } finally {
      this.pending.set(false);
    }
  }
}

/** Code technique tiré du nom : « Santé et social » donne `SANTE_ET_SOCIAL`. */
export function codeFrom(name: string): string {
  const code = name
    .normalize('NFD')
    .replace(/\p{Diacritic}/gu, '')
    .toUpperCase()
    .replace(/[^A-Z0-9]+/g, '_')
    .replace(/^[_0-9]+/, '')
    .slice(0, 50)
    .replace(/_+$/, '');
  return code || 'CATEGORIE';
}
