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
import { toSignal } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { firstValueFrom } from 'rxjs';
import { METHOD_LABELS } from '../commercial/labels';
import { toApiError } from '../core/api-error';
import { Campaigns } from '../core/campaigns';
import { Deposits } from '../core/deposits';
import { DepositAccount, PAYMENT_METHODS, PaymentMethod } from '../core/models';
import { FieldError } from '../shared/field-error';
import { applyServerErrors, focusFirstError, notBlank } from '../shared/forms';
import { Modal } from '../shared/modal';

/** Remplacé par le prix dans le code montré aux candidats ; même mot que le backend. */
const AMOUNT = '{montant}';

/** Ajout d'un numéro de dépôt, ou modification si `account` est donné. */
@Component({
  selector: 'app-deposit-account-dialog',
  imports: [FieldError, Modal, ReactiveFormsModule],
  template: `
    <app-modal
      [heading]="account() ? 'Modifier le numéro' : 'Nouveau numéro de dépôt'"
      (closed)="closed.emit()"
    >
      <form class="dialog-form" [formGroup]="form" (ngSubmit)="save()" novalidate>
        <div class="field">
          <label for="account-countryCode">Pays</label>
          <select
            id="account-countryCode"
            formControlName="countryCode"
            aria-describedby="account-countryCode-error"
            [attr.aria-invalid]="fields.countryCode.touched && fields.countryCode.invalid"
          >
            <option value="">Choisir…</option>
            @for (country of countries(); track country.code) {
              <option [value]="country.code">{{ country.nameFr }}</option>
            }
          </select>
          <app-field-error id="account-countryCode-error" [control]="fields.countryCode" />
        </div>
        <div class="field">
          <label for="account-method">Opérateur</label>
          <select
            id="account-method"
            formControlName="method"
            aria-describedby="account-method-error"
            [attr.aria-invalid]="fields.method.touched && fields.method.invalid"
          >
            <option value="">Choisir…</option>
            @for (method of methods; track method.value) {
              <option [value]="method.value">{{ method.label }}</option>
            }
          </select>
          <app-field-error id="account-method-error" [control]="fields.method" />
        </div>
        @for (field of layout; track field.name) {
          <div class="field">
            <label [for]="'account-' + field.name">{{ field.label }}</label>
            <input
              [id]="'account-' + field.name"
              type="text"
              autocomplete="off"
              [formControlName]="field.name"
              [attr.aria-describedby]="'account-' + field.name + '-error'"
              [attr.aria-invalid]="fields[field.name].touched && fields[field.name].invalid"
            />
            <app-field-error
              [id]="'account-' + field.name + '-error'"
              [control]="fields[field.name]"
            />
          </div>
        }
        <p class="hint" id="account-ussdCode-hint">
          Écrivez <strong>{{ amount }}</strong> là où le prix doit apparaître. Laissez vide si
          l’opérateur n’a pas de code, comme Wave : les candidats verront alors votre numéro.
          @if (example(); as code) {
            Pour 500 FCFA, ils composeront <strong>{{ code }}</strong>
          }
        </p>
        <p class="hint">
          Vérifiez chaque chiffre : l’argent des candidats part directement sur ce numéro.
        </p>
        @if (error(); as message) {
          <p class="alert" role="alert">{{ message }}</p>
        }
        <div class="buttons">
          <button type="submit" class="button primary" [disabled]="pending()">
            {{ account() ? 'Enregistrer' : 'Proposer aux candidats' }}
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
export class DepositAccountDialog implements OnInit {
  readonly account = input<DepositAccount>();
  readonly saved = output<DepositAccount>();
  readonly closed = output<void>();

  private readonly deposits = inject(Deposits);
  private readonly campaigns = inject(Campaigns);
  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef).nativeElement;

  protected readonly layout = [
    { name: 'number', label: 'Numéro ou code marchand' },
    { name: 'holderName', label: 'Nom du titulaire, comme l’affiche l’opérateur' },
    { name: 'ussdCode', label: 'Code USSD à composer (facultatif)' },
  ] as const;
  protected readonly methods = PAYMENT_METHODS.map((value) => ({
    value,
    label: METHOD_LABELS[value],
  }));
  /** Le pays déjà choisi reste proposé, même désactivé depuis. */
  protected readonly countries = computed(() => {
    const known = this.campaigns.countries();
    const current = this.account();
    return !current || known.some(({ code }) => code === current.countryCode)
      ? known
      : [...known, { code: current.countryCode, nameFr: current.countryName }];
  });
  protected readonly form = inject(FormBuilder).nonNullable.group({
    countryCode: ['', notBlank],
    method: ['' as PaymentMethod | '', notBlank],
    number: ['', [notBlank, Validators.maxLength(30)]],
    holderName: ['', [notBlank, Validators.maxLength(100)]],
    ussdCode: ['', Validators.maxLength(45)],
  });
  protected readonly fields = this.form.controls;
  protected readonly amount = AMOUNT;
  private readonly typedCode = toSignal(this.fields.ussdCode.valueChanges, { initialValue: '' });
  /** Ce que verra un candidat ; rien tant que la saisie n'a pas la forme d'un code. */
  protected readonly example = computed(() => {
    const code = this.typedCode().trim().replace(AMOUNT, '500');
    return /^[*#][0-9*#]*#$/.test(code) ? code : null;
  });
  protected readonly pending = signal(false);
  protected readonly error = signal<string | null>(null);

  ngOnInit(): void {
    const account = this.account();
    if (account) {
      const { countryCode, method, number, holderName, ussdCode } = account;
      this.form.reset({ countryCode, method, number, holderName, ussdCode: ussdCode ?? '' });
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
    const { countryCode, method, number, holderName, ussdCode } = this.form.getRawValue();
    const current = this.account();
    this.pending.set(true);
    try {
      this.saved.emit(
        await firstValueFrom(
          this.deposits.saveAccount(
            {
              countryCode,
              method: method as PaymentMethod,
              number: number.trim(),
              holderName: holderName.trim(),
              ussdCode: ussdCode.trim() || null,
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
