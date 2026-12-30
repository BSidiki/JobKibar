import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Type, signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { Campaigns } from '../core/campaigns';
import { DEPOSITS_URL, DEPOSIT_ACCOUNTS_URL } from '../core/deposits';
import { Deposit, DepositAccount } from '../core/models';
import { Session } from '../core/session';
import { DepositAccountPage } from './deposit-account-page';
import { DepositListPage } from './deposit-list-page';

const deposit: Deposit = {
  id: 'd1',
  reference: 'JK-PAY-1',
  status: 'A_VERIFIER',
  method: 'WAVE',
  amount: 500,
  plan: '1 mois',
  accountNumber: '70 00 00 00',
  transactionId: 'T_ABC123',
  declarations: 1,
  declaredAt: '2026-12-30T10:00:00Z',
  senderPhone: '+22670000001',
  hasProof: false,
  buyerName: 'Awa',
  buyerEmail: 'awa@exemple.test',
  decidedBy: null,
  decidedAt: null,
  refusalReason: null,
};
const account: DepositAccount = {
  id: 'a1',
  countryCode: 'BF',
  countryName: 'Burkina Faso',
  method: 'ORANGE_MONEY',
  number: '70 00 00 00',
  holderName: 'JobKibar',
  ussdCode: '*144*2*1*{montant}#',
  active: true,
  open: true,
  updatedAt: '2026-12-30T10:00:00Z',
};

describe('Dépôts directs', () => {
  let backend: HttpTestingController;
  let fixture: ComponentFixture<unknown>;
  const superAdmin = signal(true);

  beforeEach(() => {
    // jsdom ne sait pas ouvrir une fenêtre de dialogue.
    HTMLDialogElement.prototype.showModal = function () {
      this.open = true;
    };
    superAdmin.set(true);
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([]),
        { provide: Session, useValue: { canManageAccounts: superAdmin } },
        {
          provide: Campaigns,
          useValue: { countries: signal([{ code: 'BF', nameFr: 'Burkina Faso' }]) },
        },
      ],
    });
    backend = TestBed.inject(HttpTestingController);
  });

  afterEach(() => backend.verify());

  const show = (page: Type<unknown>) => (fixture = TestBed.createComponent(page));
  const root = () => fixture.nativeElement as HTMLElement;
  const settle = async () => {
    fixture.detectChanges();
    await new Promise((resolve) => setTimeout(resolve));
    fixture.detectChanges();
  };
  const reply = async (method: string, url: string, body: object | null, status = 200) => {
    await settle();
    const request = backend.expectOne((r) => r.method === method && r.url === url);
    request.flush(body, { status, statusText: String(status) });
    await settle();
    return request.request;
  };
  const listed = (...content: Deposit[]) =>
    reply('GET', DEPOSITS_URL, { content, page: 0, size: 20, totalElements: 1, totalPages: 1 });
  const button = (label: string) =>
    [...root().querySelectorAll('button')].find(
      (item) => (item.getAttribute('aria-label') ?? item.textContent?.trim()) === label,
    )!;
  const click = async (label: string) => {
    button(label).click();
    await settle();
  };

  it('ne valide qu’après la vérification sur le relevé', async () => {
    show(DepositListPage);
    const request = await listed(deposit);
    expect(request.params.get('status')).toBe('A_VERIFIER');
    expect(root().textContent).toContain('+22670000001');
    await click('Valider et activer l’abonnement');
    expect(root().querySelector('dialog')?.textContent).toContain('T_ABC123');
    button('Oui, activer Premium').click();
    await reply('POST', `${DEPOSITS_URL}/d1/validation`, null, 204);
    await listed();
    expect(root().querySelector('dialog')).toBeNull();
    expect(root().textContent).toContain('Aucun paiement en attente.');
  });

  it('rejette avec un motif, et montre un conflit', async () => {
    show(DepositListPage);
    await listed(deposit);
    await click('Rejeter la demande');
    expect(root().querySelector('[role=alert]')?.textContent).toContain('motif');
    root().querySelector('textarea')!.value = ' Introuvable. ';
    button('Rejeter la demande').click();
    const { body } = await reply(
      'POST',
      `${DEPOSITS_URL}/d1/refusal`,
      { code: 'CONFLICT', detail: 'Ce dépôt a déjà été traité. Rechargez la page.' },
      409,
    );
    expect(body).toEqual({ reason: 'Introuvable.' });
    expect(root().querySelector('[role=alert]')?.textContent).toContain('déjà été traité');
  });

  it('examine la demande choisie dans la liste', async () => {
    show(DepositListPage);
    await listed(deposit, { ...deposit, id: 'd2', reference: 'JK-PAY-2', transactionId: 'T_XYZ' });
    expect(root().querySelector('dl')?.textContent).toContain('T_ABC123');
    await click('JK-PAY-2');
    expect(root().querySelector('dl')?.textContent).toContain('T_XYZ');
  });

  it('ajoute puis retire un numéro', async () => {
    show(DepositAccountPage);
    await reply('GET', DEPOSIT_ACCOUNTS_URL, []);
    await click('Ajouter un numéro');
    const values = {
      countryCode: 'BF',
      method: 'ORANGE_MONEY',
      number: ' 70 00 00 00 ',
      holderName: 'JobKibar',
      ussdCode: '*144*2*1*{montant}#',
    };
    for (const [name, value] of Object.entries(values)) {
      const field = root().querySelector<HTMLInputElement>(`#account-${name}`)!;
      field.value = value;
      field.dispatchEvent(new Event(field.tagName === 'SELECT' ? 'change' : 'input'));
    }
    await settle();
    expect(root().querySelector('dialog')?.textContent).toContain('*144*2*1*500#');
    root().querySelector('dialog form')!.dispatchEvent(new Event('submit'));
    const created = await reply('POST', DEPOSIT_ACCOUNTS_URL, account, 201);
    expect(created.body).toEqual({ ...values, number: '70 00 00 00', active: true });
    await reply('GET', DEPOSIT_ACCOUNTS_URL, [account]);
    expect(root().textContent).toContain('Proposé');

    button('Retirer Orange Money, Burkina Faso').click();
    const removed = await reply('PUT', `${DEPOSIT_ACCOUNTS_URL}/a1`, { ...account, active: false });
    expect(removed.body).toMatchObject({ number: '70 00 00 00', active: false });
    await reply('GET', DEPOSIT_ACCOUNTS_URL, [{ ...account, active: false, open: false }]);
    expect(root().textContent).toContain('Retiré');
  });

  it('laisse les numéros en lecture seule à l’administrateur commercial', async () => {
    superAdmin.set(false);
    show(DepositAccountPage);
    await reply('GET', DEPOSIT_ACCOUNTS_URL, [account]);
    expect(root().textContent).toContain('70 00 00 00');
    expect(root().querySelectorAll('button')).toHaveLength(0);
  });
});
