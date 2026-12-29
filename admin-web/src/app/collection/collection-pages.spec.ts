import { registerLocaleData } from '@angular/common';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import localeFr from '@angular/common/locales/fr';
import { LOCALE_ID } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter, withComponentInputBinding } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { DuplicatePair, Notice } from '../core/models';
import { CollectedNoticesPage } from './collected-notices-page';
import { DuplicatesPage } from './duplicates-page';
import { stageBadge } from './stages';
import { VerificationPage } from './verification-page';

registerLocaleData(localeFr);

const NOTICES = '/api/v1/admin/notices';
const page = <T>(content: T[]) => ({
  content,
  page: 0,
  size: 20,
  totalElements: content.length,
  totalPages: 1,
});

const collected: Notice = {
  id: 'n1',
  version: 1,
  status: 'BROUILLON',
  title: 'Agents techniques',
  description: '<b>Texte</b> original',
  language: 'FR',
  organizationId: null,
  organizationName: null,
  countryId: 'bf',
  countryCode: 'BF',
  categoryId: null,
  categoryCode: null,
  sourceId: 's1',
  sourceName: 'Journal',
  sourceUrl: 'https://exemple.test/1',
  publicationDate: null,
  type: null,
  deadline: '2020-01-31',
  positionCount: 25,
  educationLevel: null,
  locality: null,
  applicationUrl: null,
  validatedByName: null,
  validatedAt: null,
  publishedAt: null,
  collectedAt: '2026-12-28T10:00:00Z',
  collectedOrganization: 'Ministère cité',
  missingFields: ['organization'],
  allowedActions: ['SUBMIT', 'ARCHIVE'],
  createdAt: '2026-12-28T10:00:00Z',
  updatedAt: '2026-12-28T10:00:00Z',
};
const published: Notice = {
  ...collected,
  id: 'n2',
  status: 'PUBLIE',
  title: 'Agents techniques (25)',
  missingFields: [],
  allowedActions: ['SUSPEND', 'ARCHIVE'],
};
const pair: DuplicatePair = { samePage: false, likeness: 82, first: collected, second: published };

describe('Pages de la collecte', () => {
  let backend: HttpTestingController;
  let harness: RouterTestingHarness;

  beforeEach(async () => {
    // jsdom ne sait pas ouvrir une fenêtre de dialogue.
    HTMLDialogElement.prototype.showModal = function () {
      this.open = true;
    };
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: LOCALE_ID, useValue: 'fr' },
        provideRouter(
          [
            { path: 'collecte/avis', component: CollectedNoticesPage },
            { path: 'collecte/verification', component: VerificationPage },
            { path: 'doublons', component: DuplicatesPage },
          ],
          withComponentInputBinding(),
        ),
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
  const reply = async (method: string, url: string, body: object | null, status = 200) => {
    await settle();
    const request = backend.expectOne((r) => r.method === method && r.url === url);
    request.flush(body, { status, statusText: String(status) });
    await settle();
    return request.request;
  };
  const references = async () => {
    await reply('GET', '/api/v1/admin/countries', page([]));
    await reply('GET', '/api/v1/admin/categories', page([]));
  };
  const button = (label: string, within = '') =>
    [...root().querySelectorAll<HTMLButtonElement>(`${within} button`)].find(
      (element) => element.textContent?.trim() === label,
    )!;
  const click = async (label: string, within = '') => {
    button(label, within).click();
    await settle();
  };

  it("affiche le premier avis collecté, ses contrôles, et bloque l'envoi incomplet", async () => {
    await harness.navigateByUrl('/collecte/avis?etape=a-completer');
    const { params } = await reply('GET', NOTICES, page([collected]));
    expect(params.get('collected')).toBe('true');
    expect(params.get('status')).toBe('BROUILLON');
    expect(params.get('complete')).toBe('false');
    await reply('GET', `${NOTICES}/n1`, collected);
    await references();
    await reply('GET', '/api/v1/admin/sources/s1', {
      id: 's1',
      active: true,
      collectionAuthorized: true,
    });
    await reply('GET', `${NOTICES}/n1/history`, page([]));
    await reply('GET', `${NOTICES}/n1/duplicates`, []);
    await reply('GET', `${NOTICES}/n1/documents`, []);

    // Le texte de la source n'est jamais interprété.
    expect(root().querySelector('.extract')?.textContent).toBe('<b>Texte</b> original');
    const warnings = [...root().querySelectorAll('#collected-panel-checks .tone-gold strong')];
    expect(warnings.map((item) => item.textContent)).toEqual([
      'Organisme reconnu',
      'Informations obligatoires',
      'Date limite',
    ]);
    expect(button('Mettre en validation').disabled).toBe(true);
    expect(button('Archiver').disabled).toBe(false);
  });

  it('demande les avis de chaque étape de la vérification', async () => {
    await harness.navigateByUrl('/collecte/verification?etape=validation&country=BF');
    await references();
    const { params } = await reply('GET', NOTICES, page([{ ...published, status: 'VALIDE' }]));
    expect(params.toString()).toContain('status=VALIDE');
    expect(params.get('country')).toBe('BF');
    // Un avis validé ne se modifie plus.
    expect(root().querySelector('[aria-label^="Examiner"]')).not.toBeNull();
    expect(root().querySelector('[aria-label^="Modifier"]')).toBeNull();
  });

  it("propose de garder l'avis publié et archive l'autre", async () => {
    await harness.navigateByUrl('/doublons');
    await reply('GET', `${NOTICES}/duplicates`, page([pair]));
    await references();
    expect(root().textContent).toContain('Titres proches à 82 %');
    await click('Fusionner');
    expect(root().querySelector('dialog .chosen strong')?.textContent).toBe(published.title);
    expect(root().querySelector('dialog')?.textContent).toContain('archivé définitivement.');
    await click('Garder cet avis', 'dialog');
    const { body } = await reply('POST', `${NOTICES}/n1/transitions`, collected);
    expect(body).toEqual({
      action: 'ARCHIVE',
      version: 1,
      comment: 'Doublon de « Agents techniques (25) »',
    });
    await reply('GET', `${NOTICES}/duplicates`, page([]));
    expect(root().querySelector('dialog')).toBeNull();
    expect(root().textContent).toContain('Aucun doublon à traiter.');
  });

  it("n'écarte pas un avis validé", async () => {
    const validated: Notice = {
      ...collected,
      status: 'VALIDE',
      allowedActions: ['PUBLISH', 'RETURN_TO_DRAFT'],
    };
    await harness.navigateByUrl('/doublons');
    await reply('GET', `${NOTICES}/duplicates`, page([{ ...pair, first: validated }]));
    await references();
    await click('Fusionner');
    expect(button('Garder cet avis', 'dialog').disabled).toBe(true);
    expect(root().querySelector('dialog .alert')?.textContent).toContain('déjà validé');
  });

  it('garde les deux avis quand ils sont différents', async () => {
    await harness.navigateByUrl('/doublons');
    await reply('GET', `${NOTICES}/duplicates`, page([pair]));
    await references();
    await click('Ignorer');
    const { body } = await reply('POST', `${NOTICES}/duplicates/distinct`, null, 204);
    expect(body).toEqual({ firstId: 'n1', secondId: 'n2' });
    await reply('GET', `${NOTICES}/duplicates`, page([]));
  });

  it("nomme l'étape de chaque avis", () => {
    expect(stageBadge(collected).label).toBe('À compléter');
    expect(stageBadge({ ...collected, missingFields: [] }).label).toBe('Nouveau');
    expect(stageBadge(published).label).toBe('Publié');
  });
});
