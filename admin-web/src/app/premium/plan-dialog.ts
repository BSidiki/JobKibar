import { Component, ElementRef, OnInit, inject, input, output, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { firstValueFrom } from 'rxjs';
import { toApiError } from '../core/api-error';
import { PremiumPlan } from '../core/models';
import { Premium } from '../core/premium';
import { FieldError } from '../shared/field-error';
import { applyServerErrors, focusFirstError, notBlank } from '../shared/forms';
import { Modal } from '../shared/modal';

const WHOLE_NUMBER = /^\d+$/;

/** Ajout d'une formule, ou modification si `plan` est donné. */
@Component({
  selector: 'app-plan-dialog',
  imports: [FieldError, Modal, ReactiveFormsModule],
  template: `
    <app-modal
      [heading]="plan() ? 'Modifier la formule' : 'Nouvelle formule'"
      (closed)="closed.emit()"
    >
      <form class="dialog-form" [formGroup]="form" (ngSubmit)="save()" novalidate>
        @for (field of layout; track field.name) {
          <div class="field">
            <label [for]="'plan-' + field.name">{{ field.label }}</label>
            <input
              [id]="'plan-' + field.name"
              type="text"
              [attr.inputmode]="field.numeric ? 'numeric' : null"
              [formControlName]="field.name"
              [attr.aria-describedby]="'plan-' + field.name + '-error'"
              [attr.aria-invalid]="fields[field.name].touched && fields[field.name].invalid"
            />
            <app-field-error
              [id]="'plan-' + field.name + '-error'"
              [control]="fields[field.name]"
            />
          </div>
        }
        @if (plan()) {
          <p class="hint">Les achats déjà faits gardent leur prix et leur durée.</p>
        }
        @if (error(); as message) {
          <p class="alert" role="alert">{{ message }}</p>
        }
        <div class="buttons">
          <button type="submit" class="button primary" [disabled]="pending()">
            {{ plan() ? 'Enregistrer' : 'Mettre en vente' }}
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
export class PlanDialog implements OnInit {
  readonly plan = input<PremiumPlan>();
  readonly saved = output<PremiumPlan>();
  readonly closed = output<void>();

  private readonly premium = inject(Premium);
  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef).nativeElement;

  protected readonly layout = [
    { name: 'nameFr', label: 'Nom en français', numeric: false },
    { name: 'nameEn', label: 'Nom en anglais', numeric: false },
    { name: 'durationDays', label: 'Durée, en jours (730 au plus)', numeric: true },
    { name: 'price', label: 'Prix, en francs CFA', numeric: true },
  ] as const;
  protected readonly form = inject(FormBuilder).nonNullable.group({
    nameFr: ['', [notBlank, Validators.maxLength(80)]],
    nameEn: ['', [notBlank, Validators.maxLength(80)]],
    durationDays: ['', [notBlank, Validators.pattern(WHOLE_NUMBER)]],
    price: ['', [notBlank, Validators.pattern(WHOLE_NUMBER)]],
  });
  protected readonly fields = this.form.controls;
  protected readonly pending = signal(false);
  protected readonly error = signal<string | null>(null);

  ngOnInit(): void {
    const plan = this.plan();
    if (plan) {
      this.form.reset({
        nameFr: plan.nameFr,
        nameEn: plan.nameEn,
        durationDays: String(plan.durationDays),
        price: String(plan.price),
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
    const current = this.plan();
    this.pending.set(true);
    try {
      this.saved.emit(
        await firstValueFrom(
          this.premium.save(
            {
              nameFr: value.nameFr.trim(),
              nameEn: value.nameEn.trim(),
              durationDays: Number(value.durationDays),
              price: Number(value.price),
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
