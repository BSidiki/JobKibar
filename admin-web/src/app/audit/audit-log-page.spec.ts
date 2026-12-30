import { registerLocaleData } from '@angular/common';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import localeFr from '@angular/common/locales/fr';
import { LOCALE_ID } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter, withComponentInputBinding } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { AuditEntry } from '../core/models';
import { AuditLogPage } from './audit-log-page';

registerLocaleData(localeFr);

const URL = '/api/v1/admin/audit-log';
const page = <T>(content: T[]) => ({
  content,
  page: 0,
  size: 20,
  totalElements: content.length,
  totalPages: 1,
});
const suspended: AuditEntry = {
  id: 'e1',
  subjectType: 'NOTICE',
  subjectId: 'n1',
  subjectLabel: 'Infirmiers',
  action: 'SUSPEND',
  fromStatus: 'PUBLIE',
  toStatus: 'SUSPENDU',
  detail: '<b>À corriger</b>',
  actorId: 'u1',
  actorName: 'Awa Traoré',
  createdAt: '2026-12-29T10:00:00Z',
};
const expired: AuditEntry = {
  ...suspended,
  id: 'e2',
  action: 'EXPIRE',
  toStatus: 'EXPIRE',
  detail: null,
  actorId: null,
  actorName: null,
};
const source: AuditEntry = {
  ...suspended,
  id: 'e3',
  subjectType: 'SOURCE',
  subjectLabel: 'Journal',
  action: 'UPDATE',
  fromStatus: null,
  toStatus: null,
  detail: 'Collecte autorisée : non → oui',
};

describe('Journal des actions', () => {
  let backend: HttpTestingController;
  let harness: RouterTestingHarness;

  beforeEach(async () => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([{ path: 'journal', component: AuditLogPage }], withComponentInputBinding()),
        { provide: LOCALE_ID, useValue: 'fr' },
      ],
    });
    backend = TestBed.inject(HttpTestingController);
    harness = await RouterTestingHarness.create();
  });

  const root = () => harness.routeNativeElement!;
  const settle = async () => {
    await new Promise((resolve) => setTimeout(resolve));
    harness.detectChanges();
  };
  const reply = async (url: string, body: object) => {
    await settle();
    const request = backend.expectOne((r) => r.url === url);
    request.flush(body);
    await settle();
    return request.request;
  };

  it('dit qui a fait quoi, sans interpréter le détail', async () => {
    await harness.navigateByUrl('/journal');
    await reply(URL, page([suspended, expired, source]));
    await reply(
      '/api/v1/admin/users',
      page([{ id: 'u1', fullName: 'Awa Traoré', roles: ['ADMIN_RECRUITMENT'] }]),
    );
    const rows = [...root().querySelectorAll('tbody tr')];
    expect(rows[0].textContent).toContain('Awa Traoré');
    expect(rows[0].textContent).toContain('ADMIN_RECRUITMENT');
    expect(rows[0].textContent).toContain('Suspension');
    expect(rows[0].textContent).toContain('Publié → Suspendu');
    expect(rows[0].querySelector('p')?.textContent).toBe('<b>À corriger</b>');
    expect(rows[0].querySelector('a')?.getAttribute('href')).toBe('/avis/n1');
    expect(rows[1].textContent).toContain('Automatique');
    expect(rows[2].textContent).toContain('Modification');
    expect(rows[2].querySelector('a')).toBeNull();
  });

  it("traduit les filtres de l'adresse en requête", async () => {
    await harness.navigateByUrl(
      '/journal?q=presse&type=SOURCE&auteur=u1&du=2026-12-01&au=2026-12-29&page=2',
    );
    const request = await reply(URL, page([]));
    expect(request.params.toString()).toBe(
      'q=presse&type=SOURCE&actorId=u1&from=2026-12-01&to=2026-12-29&page=1',
    );
    expect(root().textContent).toContain('Aucune action ne correspond');
  });

  it('change de filtre en revenant à la première page', async () => {
    await harness.navigateByUrl('/journal?du=2026-12-01&page=4');
    await reply(URL, page([suspended]));
    const type = root().querySelector<HTMLSelectElement>('#type')!;
    type.value = 'ACCOUNT';
    type.dispatchEvent(new Event('change'));
    await settle();
    expect(TestBed.inject(Router).url).toBe('/journal?du=2026-12-01&type=ACCOUNT');
  });
});
