import { Component, ElementRef, inject, input, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router } from '@angular/router';
import { toApiError } from '../core/api-error';
import { Session } from '../core/session';
import { FieldError } from '../shared/field-error';
import { focusFirstError } from '../shared/forms';

@Component({
  selector: 'app-login-page',
  imports: [ReactiveFormsModule, FieldError],
  template: `
    <main>
      <h1>JobKibar</h1>
      <p class="muted">Administration des avis de recrutement</p>
      <form class="card" [formGroup]="form" (ngSubmit)="submit()" novalidate>
        <div class="field">
          <label for="email">Adresse e-mail</label>
          <input
            id="email"
            type="email"
            autocomplete="username"
            formControlName="email"
            aria-describedby="email-error"
            [attr.aria-invalid]="email.touched && email.invalid"
          />
          <app-field-error id="email-error" [control]="email" />
        </div>
        <div class="field">
          <label for="password">Mot de passe</label>
          <input
            id="password"
            type="password"
            autocomplete="current-password"
            formControlName="password"
            aria-describedby="password-error"
            [attr.aria-invalid]="password.touched && password.invalid"
          />
          <app-field-error id="password-error" [control]="password" />
        </div>
        <div role="alert">
          @if (error(); as message) {
            <p class="alert">{{ message }}</p>
          }
        </div>
        <button type="submit" class="button primary" [disabled]="pending()">
          {{ pending() ? 'Connexion…' : 'Se connecter' }}
        </button>
      </form>
    </main>
  `,
  styles: `
    main {
      width: min(24rem, 100%);
      margin: 0 auto;
      padding: 14vh 1.25rem 2rem;
    }
    h1 {
      margin: 0;
      color: var(--primary);
      font-size: 2rem;
      letter-spacing: -0.03em;
    }
    main > p {
      margin: 0 0 1.5rem;
    }
    form {
      display: grid;
      gap: 1rem;
    }
  `,
})
export class LoginPage {
  /** Page demandée avant la connexion, lue dans l'adresse. */
  readonly retour = input<string>();

  private readonly session = inject(Session);
  private readonly router = inject(Router);
  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef).nativeElement;

  protected readonly form = inject(NonNullableFormBuilder).group({
    email: ['', [Validators.required, Validators.email]],
    password: ['', Validators.required],
  });
  protected readonly email = this.form.controls.email;
  protected readonly password = this.form.controls.password;
  protected readonly pending = signal(false);
  protected readonly error = signal<string | null>(null);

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
    this.pending.set(true);
    try {
      await this.session.login(this.email.value.trim(), this.password.value);
      await this.router.navigateByUrl(this.destination());
    } catch (error) {
      this.error.set(toApiError(error).message);
      this.password.reset();
    } finally {
      this.pending.set(false);
    }
  }

  private destination(): string {
    const url = this.retour();
    return url?.startsWith('/') && !url.startsWith('/connexion') ? url : '/avis';
  }
}
