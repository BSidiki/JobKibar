import { Component, ElementRef, inject, input, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router } from '@angular/router';
import { toApiError } from '../core/api-error';
import { Session } from '../core/session';
import { FieldError } from '../shared/field-error';
import { focusFirstError } from '../shared/forms';
import { Icon } from '../shared/icon';
import { Logo } from '../shared/logo';

@Component({
  selector: 'app-login-page',
  imports: [FieldError, Icon, Logo, ReactiveFormsModule],
  templateUrl: './login-page.html',
  styleUrl: './login-page.css',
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
    remember: [true],
  });
  protected readonly email = this.form.controls.email;
  protected readonly password = this.form.controls.password;
  protected readonly visible = signal(false);
  protected readonly forgotten = signal(false);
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
      const { email, password, remember } = this.form.getRawValue();
      await this.session.login(email.trim(), password, remember);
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
    return url?.startsWith('/') && !url.startsWith('/connexion') ? url : '/';
  }
}
