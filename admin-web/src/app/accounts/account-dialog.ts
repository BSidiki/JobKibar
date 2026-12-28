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
import {
  NonNullableFormBuilder,
  ReactiveFormsModule,
  ValidatorFn,
  Validators,
} from '@angular/forms';
import { firstValueFrom } from 'rxjs';
import { Accounts } from '../core/accounts';
import { toApiError } from '../core/api-error';
import { Account, ROLES, TemporaryPassword } from '../core/models';
import { Session } from '../core/session';
import { FieldError } from '../shared/field-error';
import { applyServerErrors, focusFirstError, notBlank } from '../shared/forms';
import { Modal } from '../shared/modal';
import { ROLE_HINTS, ROLE_LABELS } from './labels';

const atLeastOne: ValidatorFn = ({ value }) =>
  Object.values(value).some(Boolean) ? null : { atLeastOne: true };

/** Ajout d'un compte, ou modification si `account` est donné. */
@Component({
  selector: 'app-account-dialog',
  imports: [FieldError, Modal, ReactiveFormsModule],
  template: `
    <app-modal
      [heading]="account() ? 'Modifier le compte' : 'Nouveau compte'"
      (closed)="closed.emit()"
    >
      <form [formGroup]="form" (ngSubmit)="save()" novalidate>
        <div class="field">
          <label for="account-fullName">Nom complet</label>
          <input
            id="account-fullName"
            type="text"
            autocomplete="off"
            formControlName="fullName"
            aria-describedby="account-fullName-error"
            [attr.aria-invalid]="fields.fullName.touched && fields.fullName.invalid"
          />
          <app-field-error id="account-fullName-error" [control]="fields.fullName" />
        </div>
        <div class="field">
          <label for="account-email">Adresse e-mail</label>
          <input
            id="account-email"
            type="email"
            autocomplete="off"
            formControlName="email"
            aria-describedby="account-email-hint account-email-error"
            [attr.aria-invalid]="fields.email.touched && fields.email.invalid"
          />
          <p class="hint" id="account-email-hint">
            Elle sert d'identifiant de connexion. Aucun message n'y est envoyé.
          </p>
          <app-field-error id="account-email-error" [control]="fields.email" />
        </div>
        <fieldset formGroupName="roles" aria-describedby="account-roles-error">
          <legend class="label">Rôles</legend>
          @for (role of roles; track role) {
            <label class="check">
              <input
                type="checkbox"
                [id]="'account-role-' + role"
                [formControlName]="role"
                [attr.aria-invalid]="fields.roles.touched && fields.roles.invalid"
              />
              <span>
                {{ roleLabels[role] }}
                <span class="hint">{{ roleHints[role] }}</span>
              </span>
            </label>
          }
          @if (own()) {
            <p class="hint">Vous ne pouvez pas changer vos propres rôles.</p>
          }
          <div id="account-roles-error">
            @if (fields.roles.touched && fields.roles.hasError('atLeastOne')) {
              <p class="field-error">Choisissez au moins un rôle.</p>
            } @else {
              <app-field-error [control]="fields.roles" />
            }
          </div>
        </fieldset>
        @if (error(); as message) {
          <p class="alert" role="alert">{{ message }}</p>
        }
        <div class="buttons">
          <button type="submit" class="button primary" [disabled]="pending()">
            {{ account() ? 'Enregistrer' : 'Créer le compte' }}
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
    fieldset {
      min-width: 0;
      margin: 0;
      padding: 0;
      border: 0;
    }
    .check {
      display: flex;
      align-items: flex-start;
      gap: 0.6rem;
      padding: 0.35rem 0;
    }
    .check input {
      flex: none;
      width: 1.15rem;
      min-height: 1.15rem;
      margin: 0.2rem 0 0;
      accent-color: var(--primary);
    }
    .check .hint {
      display: block;
    }
    fieldset .hint {
      margin: 0;
      color: var(--muted);
      font-size: 0.875rem;
    }
  `,
})
export class AccountDialog implements OnInit {
  readonly account = input<Account>();
  readonly created = output<TemporaryPassword>();
  readonly updated = output<Account>();
  readonly closed = output<void>();

  private readonly accounts = inject(Accounts);
  private readonly session = inject(Session);
  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef).nativeElement;
  private readonly builder = inject(NonNullableFormBuilder);

  protected readonly roles = ROLES;
  protected readonly roleLabels = ROLE_LABELS;
  protected readonly roleHints = ROLE_HINTS;
  protected readonly own = computed(() => this.account()?.id === this.session.user()?.id);
  protected readonly form = this.builder.group({
    fullName: ['', [notBlank, Validators.maxLength(150)]],
    email: ['', [Validators.required, Validators.email, Validators.maxLength(254)]],
    roles: this.builder.group(
      { SUPER_ADMIN: false, ADMIN_RECRUITMENT: false, ADMIN_COMMERCIAL: false },
      { validators: atLeastOne },
    ),
  });
  protected readonly fields = this.form.controls;
  protected readonly pending = signal(false);
  protected readonly error = signal<string | null>(null);

  ngOnInit(): void {
    const account = this.account();
    if (account) {
      this.form.patchValue({ fullName: account.fullName, email: account.email });
      for (const role of account.roles) {
        this.fields.roles.controls[role].setValue(true);
      }
      if (this.own()) {
        this.fields.roles.disable();
      }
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
    const { fullName, email, roles } = this.form.getRawValue();
    const request = {
      fullName: fullName.trim(),
      email: email.trim(),
      roles: ROLES.filter((role) => roles[role]),
    };
    const id = this.account()?.id;
    this.pending.set(true);
    try {
      if (id) {
        this.updated.emit(await firstValueFrom(this.accounts.update(id, request)));
      } else {
        this.created.emit(await firstValueFrom(this.accounts.create(request)));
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
