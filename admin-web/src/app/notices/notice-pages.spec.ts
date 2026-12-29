import { registerLocaleData } from '@angular/common';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import localeFr from '@angular/common/locales/fr';
import { LOCALE_ID } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter, withComponentInputBinding } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { Notice, Translation } from '../core/models';
import { NoticeDetailPage } from './notice-detail-page';
import { NoticeFormPage } from './notice-form-page';
import { NoticeListPage } from './notice-list-page';
import { TranslationFormPage } from './translation-form-page';

registerLocaleData(localeFr);

const URL = '/api/v1/admin/notices';
const page = <T>(content: T[]) => ({
  content,
  page: 0,
  size: 20,
  totalElements: content.length,
  totalPages: 1,
});
const country = { id: 'bf', code: 'BF', nameFr: 'Burkina Faso', active: true };
const category = { id: 'sante', code: 'SANTE_SOCIAL', nameFr: 'Santé', active: true };

const draft: Notice = {
  id: 'n1',
  version: 3,
  status: 'BROUILLON',
  title: 'Infirmiers',
  description: '<b>Texte</b> original',
  language: 'FR',
  organizationId: 'o1',
  organizationName: 'Ministère de la Santé',
  countryId: 'bf',
  countryCode: 'BF',
  categoryId: 'sante',
  categoryCode: 'SANTE_SOCIAL',
  sourceId: 's1',
  sourceName: 'Journal officiel',
  sourceUrl: 'https://exemple.test/avis/1',
  publicationDate: '2026-12-28',
  type: null,
  deadline: null,
  positionCount: null,
  educationLevel: null,
  locality: null,
  applicationUrl: null,
  validatedByName: null,
  validatedAt: null,
  publishedAt: null,
  collectedAt: null,
  collectedOrganization: null,
  missingFields: [],
  allowedActions: ['SUBMIT', 'ARCHIVE'],
  createdAt: '2026-12-28T10:00:00Z',
  updatedAt: '2026-12-28T10:00:00Z',
};
const inReview: Notice = {
  ...draft,
  status: 'A_VERIFIER',
  allowedActions: ['VALIDATE', 'REJECT', 'RETURN_TO_DRAFT'],
};

const untranslated: Translation = {
  state: 'ABSENTE',
  editable: true,
  language: 'EN',
  title: null,
  description: null,
  originalFingerprint: 'empreinte',
  version: null,
  verifiedByName: null,
  verifiedAt: null,
  updatedAt: null,
};
const verified: Translation = {
  ...untranslated,
  state: 'VERIFIEE',
  title: 'Nurses',
  description: '<i>Translated</i> text',
  version: 2,
  verifiedByName: 'Awa Traoré',
  verifiedAt: '2026-12-28T10:00:00Z',
};

describe('Pages des avis', () => {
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
        provideRouter(
          [
            { path: 'avis', component: NoticeListPage },
            { path: 'avis/nouveau', component: NoticeFormPage },
            { path: 'avis/:id', component: NoticeDetailPage },
            { path: 'avis/:id/modifier', component: NoticeFormPage },
            { path: 'avis/:id/traduction', component: TranslationFormPage },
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
  /** Laisse Angular émettre ses requêtes et mettre à jour l'écran. */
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
  const open = async (url: string) => {
    await harness.navigateByUrl(url);
    await reply('GET', '/api/v1/admin/countries', page([country]));
    await reply('GET', '/api/v1/admin/categories', page([category]));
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
    field.dispatchEvent(new Event('change'));
  };

  it("traduit les filtres de l'adresse en requête et affiche les avis", async () => {
    await open('/avis?status=BROUILLON&country=BF&q=infirmier&page=2');
    const request = await reply('GET', URL, page([draft]));
    expect(request.params.toString()).toBe(
      'q=infirmier&status=BROUILLON&country=BF&sort=updatedAt,desc&page=1',
    );
    expect(root().querySelector('.country')?.getAttribute('title')).toBe('Burkina Faso');
    expect(root().querySelector('tbody a')?.textContent).toBe('Infirmiers');
  });

  it('distingue les avis collectés des avis saisis', async () => {
    await open('/avis?origine=saisie');
    const request = await reply('GET', URL, page([draft]));
    expect(request.params.get('collected')).toBe('false');
    expect(root().querySelector('.collected')).toBeNull();

    await harness.navigateByUrl('/avis?origine=collecte');
    const collected = await reply('GET', URL, page([{ ...draft, collectedAt: draft.createdAt }]));
    expect(collected.params.get('collected')).toBe('true');
    expect(root().querySelector('tbody .collected')?.textContent).toBe('Collecte');
  });

  it('signale un brouillon collecté et ses doublons possibles', async () => {
    await open('/avis/n1');
    await reply('GET', `${URL}/n1`, {
      ...draft,
      organizationId: null,
      organizationName: null,
      collectedAt: draft.createdAt,
      collectedOrganization: 'Clinique du Sahel',
    });
    const duplicate = { ...draft, id: 'n2', title: 'Infirmier', status: 'REJETE' };
    await reply('GET', `${URL}/n1/duplicates`, [duplicate]);
    expect(root().textContent).toContain('Brouillon déposé par la collecte');
    expect(root().textContent).toContain('Clinique du Sahel');
    const link = root().querySelector<HTMLAnchorElement>('.alert ul a');
    expect(link?.textContent).toBe('Infirmier');
    expect(link?.getAttribute('href')).toBe('/avis/n2');
    expect(root().querySelector('.alert ul')?.textContent).toContain('Rejeté');
  });

  it("ne cherche pas de doublons pour un avis qui n'est plus en relecture", async () => {
    await open('/avis/n1');
    await reply('GET', `${URL}/n1`, { ...draft, status: 'PUBLIE' });
    backend.expectNone(`${URL}/n1/duplicates`);
  });

  it('enregistre un brouillon avec son seul titre, sans inventer de valeur', async () => {
    await open('/avis/nouveau');
    type('#title', '  Infirmiers ');
    type('#locality', '  ');
    await click('Enregistrer le brouillon');
    const { body } = await reply('POST', URL, draft, 201);
    const { title, ...others } = body as Record<string, unknown>;
    expect(title).toBe('Infirmiers');
    expect(Object.values(others).every((value) => value === null)).toBe(true);
  });

  it('enregistre la saisie avant les pièces jointes, puis y revient', async () => {
    await open('/avis/nouveau');
    await click('3Pièces jointes');
    backend.expectNone((request) => request.method === 'POST');
    expect(root().querySelector('#title-error')?.textContent).toContain('obligatoire');

    type('#title', 'Infirmiers');
    await click('3Pièces jointes');
    await reply('POST', URL, draft, 201);
    expect(TestBed.inject(Router).url).toBe('/avis/n1/modifier?etape=3');
    await reply('GET', `${URL}/n1`, draft);
    expect(root().querySelector('app-notice-documents')).not.toBeNull();
    // Rien n'a changé depuis : l'étape suivante ne renvoie pas l'avis.
    await click('4Publication');
    await click('3Pièces jointes');
    backend.expectNone((request) => request.method === 'PUT');
  });

  it('transforme des lignes en liste, sans quitter le texte simple', async () => {
    await open('/avis/nouveau');
    const field = root().querySelector<HTMLTextAreaElement>('#description')!;
    type('#description', 'Conditions\n- Licence\nPermis B');
    field.setSelectionRange(11, field.value.length);
    root().querySelector<HTMLButtonElement>('[aria-label="Liste à puces"]')!.click();
    await settle();
    expect(field.value).toBe('Conditions\n• Licence\n• Permis B');
  });

  it('archive un avis depuis la liste, après confirmation', async () => {
    await open('/avis');
    await reply('GET', URL, page([draft]));
    root().querySelector<HTMLButtonElement>('[aria-label="Archiver Infirmiers"]')!.click();
    await settle();
    await click('Archiver', 'dialog');
    const { body } = await reply('POST', `${URL}/n1/transitions`, { ...draft, status: 'ARCHIVE' });
    expect(body).toMatchObject({ action: 'ARCHIVE', version: 3 });
    await reply('GET', URL, page([]));
    expect(root().querySelector('dialog')).toBeNull();
  });

  it("n'envoie pas un avis incomplet en validation", async () => {
    await open('/avis/nouveau');
    type('#title', 'Infirmiers');
    await click('4Publication');
    await click('Mettre en validation');
    backend.expectNone((request) => request.method === 'POST');
    expect(root().querySelectorAll('.field-error').length).toBe(8);
  });

  it('modifie la version relue et signale un conflit sans perdre la saisie', async () => {
    await open('/avis/n1/modifier');
    await reply('GET', `${URL}/n1`, draft);
    type('#title', 'Sages-femmes');
    await click('Enregistrer le brouillon');
    const conflict = { code: 'CONFLICT', detail: 'Cet avis a été modifié.', errors: [] };
    const { body } = await reply('PUT', `${URL}/n1`, conflict, 409);
    expect(body).toMatchObject({ version: 3, organizationId: 'o1', sourceId: 's1' });
    expect(root().textContent).toContain('Cet avis a été modifié.');
    expect(root().querySelector<HTMLInputElement>('#title')!.value).toBe('Sages-femmes');
  });

  it("empêche de modifier un avis publié depuis l'adresse", async () => {
    await open('/avis/n1/modifier');
    await reply('GET', `${URL}/n1`, { ...draft, status: 'PUBLIE' });
    expect(root().querySelector('form')).toBeNull();
  });

  it("affiche le texte sans l'interpréter et bloque l'envoi d'un avis incomplet", async () => {
    await open('/avis/n1');
    await reply('GET', `${URL}/n1`, { ...draft, missingFields: ['sourceUrl'] });
    expect(root().querySelector('.description')?.textContent).toBe('<b>Texte</b> original');
    expect(root().querySelector('.warning')?.textContent).toContain('Lien vers l’avis d’origine');
    const submit = [...root().querySelectorAll('button')].find((button) =>
      button.textContent?.includes('Mettre en validation'),
    );
    expect(submit?.disabled).toBe(true);
  });

  it('exige un motif de rejet, puis transmet la version relue', async () => {
    await open('/avis/n1');
    await reply('GET', `${URL}/n1`, inReview);
    await reply('GET', `${URL}/n1/history`, page([]));
    await click('Rejeter');
    await click('Rejeter', 'dialog');
    backend.expectNone((request) => request.method === 'POST');
    expect(root().textContent).toContain('Indiquez un motif.');

    type('#comment', ' Doublon ');
    await click('Rejeter', 'dialog');
    const rejected = { ...inReview, version: 4, status: 'REJETE', allowedActions: ['ARCHIVE'] };
    const { body } = await reply('POST', `${URL}/n1/transitions`, rejected);
    expect(body).toEqual({ action: 'REJECT', version: 3, comment: 'Doublon' });
    expect(root().querySelector('dialog')).toBeNull();
    expect(root().querySelector('app-status-badge')?.textContent).toBe('Rejeté');
  });

  it('choisit la source ajoutée pendant la saisie, sans autoriser la collecte', async () => {
    await open('/avis/nouveau');
    await click('Nouvelle source');
    expect(root().querySelector('#source-collectionAuthorized')).toBeNull();
    type('#source-name', 'Journal');
    type('#source-url', 'https://journal.exemple.test');
    await click('Ajouter', 'dialog');
    const created = { id: 's9', name: 'Journal', url: 'https://journal.exemple.test' };
    const { body } = await reply('POST', '/api/v1/admin/sources', created, 201);
    expect(body).toMatchObject({ collectionAuthorized: false, organizationId: null, active: true });
    expect(root().querySelector('dialog')).toBeNull();
    expect(root().querySelector<HTMLInputElement>('#sourceId')!.value).toBe('Journal');
  });

  it("présente la traduction à part, sans l'interpréter ni remplacer l'original", async () => {
    await open('/avis/n1');
    await reply('GET', `${URL}/n1`, { ...draft, status: 'PUBLIE' });
    await reply('GET', `${URL}/n1/translation`, verified);
    expect(root().querySelector('.identity h2')?.textContent).toBe('Infirmiers');
    const section = root().querySelector('app-notice-translation')!;
    expect(section.textContent).toContain('Relue par Awa Traoré');
    expect(section.querySelector('.description')?.textContent).toBe('<i>Translated</i> text');
    expect(section.querySelector('a')?.getAttribute('href')).toBe('/avis/n1/traduction');
  });

  it("ne propose pas de traduire un avis qui ne s'y prête pas", async () => {
    await open('/avis/n1');
    await reply('GET', `${URL}/n1`, { ...draft, description: null });
    await reply('GET', `${URL}/n1/translation`, { ...untranslated, editable: false });
    expect(root().querySelector('app-notice-translation a')).toBeNull();
  });

  const openTranslation = async (translation: Translation) => {
    await harness.navigateByUrl('/avis/n1/traduction');
    await reply('GET', `${URL}/n1/translation`, translation);
    await reply('GET', `${URL}/n1`, draft);
  };

  it("enregistre une traduction sans la dire relue tant que ce n'est pas confirmé", async () => {
    await openTranslation(untranslated);
    expect(root().querySelector('.original')?.textContent).toContain('<b>Texte</b> original');
    type('#title', ' Nurses ');
    await click('Enregistrer la traduction');
    backend.expectNone((request) => request.method === 'PUT');
    expect(root().querySelector('#description-error')?.textContent).toContain('obligatoire');

    type('#description', 'Text');
    await click('Enregistrer la traduction');
    const { body } = await reply('PUT', `${URL}/n1/translation`, verified);
    expect(body).toEqual({
      title: 'Nurses',
      description: 'Text',
      verified: false,
      originalFingerprint: 'empreinte',
      version: null,
    });
  });

  it('demande une nouvelle relecture à chaque modification et garde la saisie en cas de conflit', async () => {
    await openTranslation(verified);
    const box = root().querySelector<HTMLInputElement>('input[type=checkbox]')!;
    expect(box.checked).toBe(false);
    box.click();
    type('#title', 'Registered nurses');
    await click('Enregistrer la traduction');
    const conflict = { code: 'CONFLICT', detail: 'Le texte original a changé.', errors: [] };
    const { body } = await reply('PUT', `${URL}/n1/translation`, conflict, 409);
    expect(body).toMatchObject({ verified: true, version: 2 });
    expect(root().textContent).toContain('Le texte original a changé.');
    expect(root().querySelector<HTMLInputElement>('#title')!.value).toBe('Registered nurses');

    // Recharger relit aussi l'original, et la relecture reste à refaire.
    vi.spyOn(window, 'confirm').mockReturnValue(true);
    await click('Recharger la version enregistrée');
    await reply('GET', `${URL}/n1/translation`, { ...verified, state: 'PERIMEE' });
    await reply('GET', `${URL}/n1`, { ...draft, title: 'Infirmiers diplômés' });
    expect(root().querySelector('.original')?.textContent).toContain('Infirmiers diplômés');
    expect(root().querySelector('.warning')?.textContent).toContain('a changé');
    expect(root().querySelector<HTMLInputElement>('input[type=checkbox]')!.checked).toBe(false);
  });
});
