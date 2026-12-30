import { registerLocaleData } from '@angular/common';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import localeFr from '@angular/common/locales/fr';
import { LOCALE_ID } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter, withComponentInputBinding } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { Candidate } from '../core/models';
import { CandidateListPage } from './candidate-list-page';

registerLocaleData(localeFr);

const URL = '/api/v1/admin/candidates';
const page = <T>(content: T[]) => ({
  content,
  page: 0,
  size: 20,
  totalElements: content.length,
  totalPages: 1,
});
const counts = { total: 2, active: 1, unverified: 0, suspended: 1 };
const hawa: Candidate = {
  id: 'c1',
  email: 'hawa@exemple.test',
  phone: '+22370000001',
  fullName: 'Hawa Issoufou',
  country: 'ML',
  state: 'ACTIF',
  emailVerified: true,
  createdAt: '2026-12-28T10:00:00Z',
  lastLoginAt: null,
};

describe('Candidats', () => {
  let backend: HttpTestingController;
  let harness: RouterTestingHarness;

  beforeEach(async () => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter(
          [{ path: 'candidats', component: CandidateListPage }],
          withComponentInputBinding(),
        ),
        { provide: LOCALE_ID, useValue: 'fr' },
      ],
    });
    backend = TestBed.inject(HttpTestingController);
    harness = await RouterTestingHarness.create();
  });
  afterEach(() => backend.verify());

  const root = () => harness.routeNativeElement!;
  const settle = async () => {
    await new Promise((resolve) => setTimeout(resolve));
    harness.detectChanges();
  };
  const reply = async (method: string, url: string, body: object) => {
    await settle();
    const request = backend.expectOne((r) => r.method === method && r.url === url);
    request.flush(body);
    await settle();
    return request.request;
  };
  const open = async (url: string, content: Candidate[]) => {
    await harness.navigateByUrl(url);
    const request = await reply('GET', URL, page(content));
    await reply('GET', `${URL}/counts`, counts);
    return request;
  };
  const press = async (selector: string) => {
    root().querySelector<HTMLElement>(selector)!.click();
    await settle();
  };

  it("traduit les filtres de l'adresse en requête", async () => {
    const request = await open('/candidats?q=hawa&etat=SUSPENDU&pays=ML&page=2', []);
    expect(request.params.toString()).toBe('q=hawa&state=SUSPENDU&country=ML&page=1');
  });

  it('exige un motif avant de suspendre', async () => {
    await open('/candidats', [hawa]);
    await press('button.danger');
    await press('dialog button[type=submit]');
    expect(root().querySelector('dialog [role=alert]')?.textContent).toContain('motif');
    root().querySelector('textarea')!.value = ' Faux profil ';
    await press('dialog button[type=submit]');
    const suspended: Candidate = { ...hawa, state: 'SUSPENDU' };
    const { body } = await reply('POST', `${URL}/c1/suspend`, suspended);
    expect(body).toEqual({ reason: 'Faux profil' });
    await reply('GET', URL, page([suspended]));
    await reply('GET', `${URL}/counts`, counts);
    expect(root().querySelector('dialog')).toBeNull();
    expect(root().querySelector('tbody .badge')?.textContent).toBe('Suspendu');
  });

  it('réactive un compte suspendu', async () => {
    await open('/candidats', [{ ...hawa, state: 'SUSPENDU' }]);
    await press('button[title^="Réactiver"]');
    await reply('POST', `${URL}/c1/reactivate`, hawa);
    await reply('GET', URL, page([hawa]));
    await reply('GET', `${URL}/counts`, counts);
    expect(root().querySelector('tbody .badge')?.textContent).toBe('Actif');
  });
});
