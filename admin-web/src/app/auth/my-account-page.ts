import { Component, ElementRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router } from '@angular/router';
import { roleNames } from '../accounts/labels';
import { toApiError } from '../core/api-error';
import { Flash } from '../core/flash';
import { Session } from '../core/session';
import { FieldError } from '../shared/field-error';
import { PageHeader } from '../shared/page-header';
import { applyServerErrors, focusFirstError, newPassword, sameAs } from '../shared/forms';

/** Informations de la personne connectée et changement de son mot de passe. */
@Component({
  selector: 'app-my-account-page',
  imports: [FieldError, PageHeader, ReactiveFormsModule],
  template: `
    @if (session.user(); as user) {
      <app-page-header
        icon="user-circle"
        heading="Mon compte"
        [subtitle]="user.fullName + ', ' + user.email + ', ' + roleNames(user.roles)"
      />
      @if (user.mustChangePassword) {
        <p class="alert warning">
          Votre mot de passe est provisoire. Choisissez le vôtre pour accéder à l'administration.
        </p>
      }
      <form class="card" [formGroup]="form" (ngSubmit)="submit()" novalidate>
        <h2>Changer mon mot de passe</h2>
        <!-- Permet au gestionnaire de mots de passe de rattacher le nouveau au bon compte. -->
        <input type="email" autocomplete="username" hidden readonly [value]="user.email" />
        <div class="field">
          <label for="currentPassword">{{
            user.mustChangePassword ? 'Mot de passe provisoire' : 'Mot de passe actuel'
          }}</label>
          <input
            id="currentPassword"
            [type]="visible() ? 'text' : 'password'"
            autocomplete="current-password"
            formControlName="currentPassword"
            aria-describedby="currentPassword-error"
            [attr.aria-invalid]="fields.currentPassword.touched && fields.currentPassword.invalid"
          />
          <app-field-error id="currentPassword-error" [control]="fields.currentPassword" />
        </div>
        <div class="field">
          <label for="newPassword">Nouveau mot de passe</label>
          <input
            id="newPassword"
            [type]="visible() ? 'text' : 'password'"
            autocomplete="new-password"
            formControlName="newPassword"
            aria-describedby="newPassword-hint newPassword-error"
            [attr.aria-invalid]="fields.newPassword.touched && fields.newPassword.invalid"
          />
          <p class="hint" id="newPassword-hint">
            Au moins 12 caractères. Une suite de plusieurs mots est facile à retenir.
          </p>
          <app-field-error id="newPassword-error" [control]="fields.newPassword" />
        </div>
        <div class="field">
          <label for="confirmation">Nouveau mot de passe, une seconde fois</label>
          <input
            id="confirmation"
            [type]="visible() ? 'text' : 'password'"
            autocomplete="new-password"
            formControlName="confirmation"
            aria-describedby="confirmation-error"
            [attr.aria-invalid]="fields.confirmation.touched && fields.confirmation.invalid"
          />
          <app-field-error id="confirmation-error" [control]="fields.confirmation" />
        </div>
        <label class="check">
          <input type="checkbox" #box [checked]="visible()" (change)="visible.set(box.checked)" />
          Afficher les mots de passe
        </label>
        <p class="muted">Vos sessions ouvertes sur d'autres appareils seront fermées.</p>
        @if (error(); as message) {
          <p class="alert" role="alert">{{ message }}</p>
        }
        <div class="buttons">
          <button type="submit" class="button primary" [disabled]="pending()">
            {{ pending() ? 'Enregistrement…' : 'Changer le mot de passe' }}
          </button>
        </div>
      </form>
    }
  `,
  styles: `
    form,
    .alert.warning {
      max-width: 34rem;
    }
    .alert.warning {
      margin-bottom: 1.25rem;
    }
    form {
      display: grid;
      gap: 1rem;
    }
    h2,
    form > p {
      margin: 0;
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
export class MyAccountPage {
  protected readonly session = inject(Session);
  private readonly router = inject(Router);
  private readonly flash = inject(Flash);
  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef).nativeElement;

  protected readonly form = inject(NonNullableFormBuilder).group({
    currentPassword: ['', Validators.required],
    newPassword: ['', [Validators.required, newPassword]],
    confirmation: ['', [Validators.required, sameAs('newPassword')]],
  });
  protected readonly fields = this.form.controls;
  protected readonly roleNames = roleNames;
  protected readonly visible = signal(false);
  protected readonly pending = signal(false);
  protected readonly error = signal<string | null>(null);

  constructor() {
    this.fields.newPassword.valueChanges
      .pipe(takeUntilDestroyed())
      .subscribe(() => this.fields.confirmation.updateValueAndValidity());
  }

  protected async submit(): Promise<void> {
    if (this.pending()) {
      return;
    }
    this.error.set(null);
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      focusFirstError(this.host);
      return;
    }
    const wasTemporary = this.session.mustChangePassword();
    const value = this.form.getRawValue();
    this.pending.set(true);
    try {
      await this.session.changePassword(value.currentPassword, value.newPassword);
      this.form.reset();
      this.visible.set(false);
      this.flash.success('Mot de passe changé.');
      if (wasTemporary) {
        await this.router.navigateByUrl('/');
      }
    } catch (error) {
      const { message, fields } = toApiError(error);
      this.error.set([message, ...applyServerErrors(this.form, fields)].join(' '));
      focusFirstError(this.host);
    } finally {
      this.pending.set(false);
    }
  }
}
