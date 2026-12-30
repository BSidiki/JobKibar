import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter, withComponentInputBinding } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { routes } from '../app.routes';
import { authInterceptor } from '../core/auth-interceptor';
import { NOTICES_URL } from '../core/notices';
import { REPORTS_URL } from '../core/reports';
import { Account } from '../core/models';

const ACCOUNTS = '/api/v1/admin/users';
const page = <T>(content: T[]) => ({
  content,
  page: 0,
  size: 20,
  totalElements: content.length,
  totalPages: 1,
});
const awa: Account = {
  id: 'u1',
  email: 'awa@exemple.test',
  fullName: 'Awa Traoré',
  roles: ['ADMIN_RECRUITMENT'],
  active: true,
  temporaryPasswordExpiresAt: null,
  lastLoginAt: null,
  createdAt: '2026-12-28T10:00:00Z',
};
const provisional = { ...awa, temporaryPasswordExpiresAt: '2099-01-04T10:00:00Z' };
const session = (role: string, mustChangePassword = false) => ({
  accessToken: 'access',
  refreshToken: 'refresh',
  user: { id: 'me', email: 'moi@exemple.test', fullName: 'Moi', roles: [role], mustChangePassword },
});

describe('Comptes', () => {
  let backend: HttpTestingController;
  let harness: RouterTestingHarness;

  const start = async (user: object) => {
    localStorage.setItem('jobkibar.admin.session', JSON.stringify(user));
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting(),
        provideRouter(routes, withComponentInputBinding()),
      ],
    });
    backend = TestBed.inject(HttpTestingController);
    harness = await RouterTestingHarness.create();
  };

  beforeEach(() => localStorage.clear());
  afterEach(() => {
    // Compteurs de l'en-tête, sans rapport avec les comptes.
    backend.match(({ url }) => url === REPORTS_URL || url === `${NOTICES_URL}/counts`);
    backend.verify();
  });

  const root = () => harness.fixture.nativeElement as HTMLElement;
  const settle = async () => {
    await new Promise((resolve) => setTimeout(resolve));
    harness.detectChanges();
  };
  const reply = async (method: string, url: string, body: object, status = 200) => {
    await settle();
    const request = backend.expectOne((r) => r.method === method && r.url === url);
    request.flush(body, { status, statusText: String(status) });
    await settle();
    return request.request;
  };
  const click = async (label: string, within = '') => {
    const button = [...root().querySelectorAll<HTMLElement>(`${within} button`)].find(
      (element) => element.textContent?.trim() === label,
    );
    expect(button, label).toBeDefined();
    button!.click();
    await settle();
  };
  const type = (selector: string, value: string) => {
    const field = root().querySelector<HTMLInputElement>(selector)!;
    field.value = value;
    field.dispatchEvent(new Event('input'));
  };
  const openAccount = async (account: Account) => {
    await harness.navigateByUrl(`/comptes/${account.id}`);
    await reply('GET', `${ACCOUNTS}/${account.id}`, account);
    await reply('GET', `${ACCOUNTS}/${account.id}/history`, page([]));
  };

  it('crée un compte et affiche une seule fois son mot de passe provisoire', async () => {
    await start(session('SUPER_ADMIN'));
    await harness.navigateByUrl('/comptes?q=awa&role=SUPER_ADMIN&etat=desactive');
    const { params } = await reply('GET', ACCOUNTS, page([]));
    expect(params.toString()).toBe('q=awa&role=SUPER_ADMIN&active=false&sort=fullName&page=0');

    await click('Nouveau compte');
    type('#account-fullName', ' Awa Traoré ');
    type('#account-email', 'awa@exemple.test');
    await click('Créer le compte', 'dialog');
    expect(root().querySelector('dialog')?.textContent).toContain('Choisissez au moins un rôle.');
    root().querySelector<HTMLInputElement>('#account-role-ADMIN_RECRUITMENT')!.click();
    await click('Créer le compte', 'dialog');
    const { body } = await reply('POST', ACCOUNTS, {
      user: provisional,
      temporaryPassword: 'k7mp-x2hd-9wqa-tr4e',
    });
    expect(body).toEqual({
      fullName: 'Awa Traoré',
      email: 'awa@exemple.test',
      roles: ['ADMIN_RECRUITMENT'],
    });
    await reply('GET', ACCOUNTS, page([provisional]));
    expect(root().querySelector('dialog code')?.textContent).toBe('k7mp-x2hd-9wqa-tr4e');
    await click("J'ai terminé", 'dialog');
    expect(root().textContent).not.toContain('k7mp');
  });

  it('désactive un compte après confirmation, et montre un refus sans fermer la fenêtre', async () => {
    await start(session('SUPER_ADMIN'));
    await openAccount(awa);
    await click('Désactiver');
    backend.expectNone((request) => request.method === 'POST');
    await click('Désactiver', 'dialog');
    const refusal = { code: 'CONFLICT', detail: 'Il doit rester un super administrateur.' };
    await reply('POST', `${ACCOUNTS}/u1/deactivate`, refusal, 409);
    expect(root().querySelector('dialog .alert')?.textContent).toContain('Il doit rester');
    await click('Désactiver', 'dialog');
    await reply('POST', `${ACCOUNTS}/u1/deactivate`, { ...awa, active: false });
    await reply('GET', `${ACCOUNTS}/u1/history`, page([]));
    expect(root().querySelector('dialog')).toBeNull();
    expect(root().querySelector('app-active-badge')?.textContent).toBe('Désactivé');
  });

  it('remet un mot de passe provisoire après confirmation', async () => {
    await start(session('SUPER_ADMIN'));
    await openAccount(awa);
    await click('Remettre un mot de passe provisoire');
    await click('Remplacer le mot de passe', 'dialog');
    const issued = { user: provisional, temporaryPassword: 'abcd-efgh-jkmn-pqrs' };
    await reply('POST', `${ACCOUNTS}/u1/reset-password`, issued);
    await reply('GET', `${ACCOUNTS}/u1/history`, page([]));
    expect(root().querySelector('dialog code')?.textContent).toBe('abcd-efgh-jkmn-pqrs');
  });

  it("ne propose pas de se retirer ses propres droits, mais garde ses rôles à l'envoi", async () => {
    await start(session('SUPER_ADMIN'));
    const me: Account = { ...awa, id: 'me', roles: ['SUPER_ADMIN'] };
    await openAccount(me);
    const labels = [...root().querySelectorAll('.card button')].map((b) => b.textContent?.trim());
    expect(labels).toEqual(['Modifier']);
    await click('Modifier');
    expect(root().querySelector<HTMLInputElement>('#account-role-SUPER_ADMIN')!.disabled).toBe(
      true,
    );
    await click('Enregistrer', 'dialog');
    const { body } = await reply('PUT', `${ACCOUNTS}/me`, me);
    expect(body).toMatchObject({ roles: ['SUPER_ADMIN'] });
    await reply('POST', '/api/v1/auth/refresh', session('SUPER_ADMIN'));
    await reply('GET', `${ACCOUNTS}/me/history`, page([]));
  });

  it('réserve les comptes au super administrateur', async () => {
    await start(session('ADMIN_RECRUITMENT'));
    await harness.navigateByUrl('/comptes');
    expect(TestBed.inject(Router).url).toBe('/acces-refuse');
    expect(root().querySelector('nav')?.textContent).not.toContain('Comptes');
  });

  it("impose de remplacer un mot de passe provisoire avant d'ouvrir l'administration", async () => {
    await start(session('ADMIN_RECRUITMENT', true));
    await harness.navigateByUrl('/avis');
    expect(TestBed.inject(Router).url).toBe('/mon-compte');
    expect(root().querySelector('nav')).toBeNull();

    type('#currentPassword', 'k7mp-x2hd-9wqa-tr4e');
    type('#newPassword', 'une phrase à retenir');
    type('#confirmation', 'une autre phrase');
    await click('Changer le mot de passe');
    expect(root().textContent).toContain('Les deux saisies sont différentes.');
    type('#confirmation', 'une phrase à retenir');
    await click('Changer le mot de passe');
    const wrong = {
      code: 'VALIDATION_FAILED',
      detail: 'Les données envoyées sont invalides.',
      errors: [{ field: 'currentPassword', message: 'Le mot de passe actuel est incorrect.' }],
    };
    await reply('POST', '/api/v1/account/password', wrong, 400);
    expect(root().querySelector('#currentPassword-error')?.textContent).toContain('incorrect');

    type('#currentPassword', 'k7mp-x2hd-9wqa-tr4f');
    await click('Changer le mot de passe');
    const request = await reply(
      'POST',
      '/api/v1/account/password',
      session('ADMIN_COMMERCIAL', false),
    );
    expect(request.headers.get('Authorization')).toBe('Bearer access');
    expect(request.body).toEqual({
      currentPassword: 'k7mp-x2hd-9wqa-tr4f',
      newPassword: 'une phrase à retenir',
    });
    expect(root().textContent).toContain('Mot de passe changé.');
    await vi.waitFor(() => expect(TestBed.inject(Router).url).toBe('/tableau-de-bord'));
    await settle();
    backend.expectOne('/api/v1/admin/dashboard');
    backend.expectOne((request) => request.url === '/api/v1/admin/premium/deposits');
  });
});
