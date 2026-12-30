import { registerLocaleData } from '@angular/common';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import localeFr from '@angular/common/locales/fr';
import { LOCALE_ID } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter, withComponentInputBinding } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { Report } from '../core/models';
import { NoticeReports } from './notice-reports';
import { ReportListPage } from './report-list-page';

registerLocaleData(localeFr);

const URL = '/api/v1/admin/reports';
const page = <T>(content: T[]) => ({
  content,
  page: 0,
  size: 20,
  totalElements: content.length,
  totalPages: 1,
});
const pending: Report = {
  id: 'r1',
  noticeId: 'n1',
  noticeTitle: 'Infirmiers',
  noticeStatus: 'PUBLIE',
  reason: 'DATE_LIMITE',
  message: '<b>Le 15</b>, pas le 5',
  status: 'A_TRAITER',
  comment: null,
  handledByName: null,
  handledAt: null,
  createdAt: '2026-12-28T10:00:00Z',
};
const handled: Report = {
  ...pending,
  id: 'r3',
  status: 'SANS_SUITE',
  comment: 'Date exacte',
  handledByName: 'Awa Traoré',
  handledAt: '2026-12-28T12:00:00Z',
};

describe('Signalements', () => {
  let backend: HttpTestingController;
  let harness: RouterTestingHarness;

  beforeEach(async () => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter(
          [
            { path: 'signalements', component: ReportListPage },
            { path: 'avis/:noticeId', component: NoticeReports },
          ],
          withComponentInputBinding(),
        ),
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
  const reply = async (method: string, url: string, body: object | null, status = 200) => {
    await settle();
    const request = backend.expectOne((r) => r.method === method && r.url === url);
    request.flush(body, { status, statusText: String(status) });
    await settle();
    return request.request;
  };
  const click = async (label: string) => {
    const button = [...root().querySelectorAll('button')].find(
      (element) => element.textContent?.trim() === label,
    );
    expect(button, label).toBeDefined();
    button!.click();
    await settle();
  };

  it("montre d'abord ce qui reste à traiter, sans interpréter le message", async () => {
    await harness.navigateByUrl('/signalements');
    const request = await reply('GET', URL, page([pending]));
    expect(request.params.toString()).toBe('status=A_TRAITER&page=0');
    expect(root().querySelector('.problem p')?.textContent).toBe('<b>Le 15</b>, pas le 5');
    expect(root().querySelector('tbody a')?.getAttribute('href')).toBe('/avis/n1');
  });

  it("traduit les filtres de l'adresse en requête", async () => {
    await harness.navigateByUrl('/signalements?status=tous&q=lieu&motif=FRAUDE&page=3');
    const request = await reply('GET', URL, page([]));
    expect(request.params.toString()).toBe('q=lieu&reason=FRAUDE&page=2');
    expect(root().textContent).toContain('Aucun signalement ne correspond');
  });

  it('compte par statut et rejette depuis la liste, après confirmation', async () => {
    await harness.navigateByUrl('/signalements');
    await reply('GET', URL, page([pending]));
    await reply('GET', `${URL}/counts`, { A_TRAITER: 2, CORRIGE: 1, SANS_SUITE: 3 });
    const tabs = [...root().querySelectorAll('.tabs a')].map((tab) => tab.textContent?.trim());
    expect(tabs).toEqual(['Tous (6)', 'En attente (2)', 'Traités (1)', 'Rejetés (3)']);
    root().querySelector<HTMLElement>('button[title="Rejeter"]')!.click();
    await settle();
    backend.expectNone((request) => request.method === 'POST');
    root().querySelector('textarea')!.value = ' Date exacte ';
    await click('Rejeter');
    const { body } = await reply('POST', `${URL}/handling`, null, 204);
    expect(body).toEqual({ ids: ['r1'], outcome: 'SANS_SUITE', comment: 'Date exacte' });
    await reply('GET', URL, page([]));
    await reply('GET', `${URL}/counts`, { A_TRAITER: 1, CORRIGE: 1, SANS_SUITE: 4 });
    expect(root().querySelector('dialog')).toBeNull();
    expect(root().textContent).toContain('Aucun signalement en attente.');
  });

  it("n'affiche rien sur un avis sans signalement", async () => {
    await harness.navigateByUrl('/avis/n1');
    const request = await reply('GET', URL, page([]));
    expect(request.params.get('noticeId')).toBe('n1');
    expect(root().querySelector('section')).toBeNull();
  });

  it('traite seulement les signalements cochés, puis recharge', async () => {
    await harness.navigateByUrl('/avis/n1');
    await reply('GET', URL, page([pending, { ...pending, id: 'r2' }, handled]));
    expect(root().querySelector('details')?.textContent).toContain('Awa Traoré');
    const boxes = root().querySelectorAll<HTMLInputElement>('input[type=checkbox]');
    expect([...boxes].map((box) => box.checked)).toEqual([true, true]);
    boxes[1].click();
    root().querySelector('textarea')!.value = ' Corrigé ';
    await click('Marquer comme traité');
    const { body } = await reply('POST', `${URL}/handling`, null, 204);
    expect(body).toEqual({ ids: ['r1'], outcome: 'CORRIGE', comment: 'Corrigé' });
    await reply('GET', URL, page([handled]));
    expect(root().querySelector('form')).toBeNull();
  });

  it('garde la note si un collègue a déjà traité un signalement', async () => {
    await harness.navigateByUrl('/avis/n1');
    await reply('GET', URL, page([pending]));
    root().querySelector('textarea')!.value = 'Ma note';
    await click('Rejeter');
    const conflict = { code: 'CONFLICT', detail: 'Déjà traité.', errors: [] };
    await reply('POST', `${URL}/handling`, conflict, 409);
    expect(root().querySelector('[role=alert]')?.textContent).toContain('Déjà traité.');
    expect(root().querySelector('textarea')!.value).toBe('Ma note');
  });
});
