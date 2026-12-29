import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter, withComponentInputBinding } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { Organization, Source } from '../core/models';
import { codeFrom } from './category-dialog';
import { CategoryListPage } from './category-list-page';
import { OrganizationListPage } from './organization-list-page';
import { SourceListPage } from './source-list-page';

const ORGANIZATIONS = '/api/v1/admin/organizations';
const SOURCES = '/api/v1/admin/sources';
const page = <T>(content: T[]) => ({
  content,
  page: 0,
  size: 20,
  totalElements: content.length,
  totalPages: 1,
});
const burkina = { id: 'bf', code: 'BF', nameFr: 'Burkina Faso', active: true };
const mali = { id: 'ml', code: 'ML', nameFr: 'Mali', active: false };
const niger = { id: 'ne', code: 'NE', nameFr: 'Niger', active: false };

const organization: Organization = {
  id: 'o1',
  name: 'Ministère de la Snaté',
  acronym: 'MS',
  countryId: 'ml',
  countryCode: 'ML',
  websiteUrl: 'https://sante.exemple.test',
  sector: 'ADMINISTRATION',
  active: true,
};
const source: Source = {
  id: 's1',
  name: 'Journal officiel',
  url: 'https://journal.exemple.test',
  countryId: 'bf',
  countryCode: 'BF',
  organizationId: 'o1',
  organizationName: 'Ministère',
  collectionAuthorized: true,
  active: true,
};

describe('Pages des organismes et des sources', () => {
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
            { path: 'organismes', component: OrganizationListPage },
            { path: 'sources', component: SourceListPage },
            { path: 'categories', component: CategoryListPage },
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
  const open = async (url: string, list: string, content: object[]) => {
    await harness.navigateByUrl(url);
    await reply('GET', '/api/v1/admin/countries', page([burkina, mali, niger]));
    await reply('GET', '/api/v1/admin/categories', page([]));
    const request = await reply('GET', list, page(content));
    if (list === SOURCES) {
      await reply('GET', '/api/v1/admin/notices/duplicates', page([]));
    }
    return request;
  };
  const click = async (label: string, within = '') => {
    const button = [...root().querySelectorAll<HTMLElement>(`${within} button`)].find(
      (element) =>
        element.textContent?.trim() === label ||
        element.getAttribute('aria-label')?.startsWith(`${label} `),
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

  it("traduit les filtres de l'adresse en requête", async () => {
    const url = '/organismes?q=sante&countryId=bf&etat=desactive&page=2';
    const request = await open(url, ORGANIZATIONS, [{ ...organization, active: false }]);
    expect(request.params.toString()).toBe('q=sante&countryId=bf&active=false&sort=name&page=1');
    expect(root().querySelector('app-active-badge')?.textContent).toBe('Désactivé');
  });

  it("corrige le nom d'un organisme sans changer ses autres informations", async () => {
    await open('/organismes', ORGANIZATIONS, [organization]);
    await click('Modifier');
    const options = [...root().querySelectorAll('#org-countryId option')];
    // Le Mali, désactivé mais déjà choisi, reste proposé ; pas le Niger.
    expect(options.map((option) => option.textContent)).toEqual([
      'Régional ou international',
      'Burkina Faso',
      'Mali',
    ]);
    type('#org-name', ' Ministère de la Santé ');
    await click('Enregistrer', 'dialog');
    const corrected = { ...organization, name: 'Ministère de la Santé' };
    const { body } = await reply('PUT', `${ORGANIZATIONS}/o1`, corrected);
    expect(body).toEqual({
      name: 'Ministère de la Santé',
      acronym: 'MS',
      countryId: 'ml',
      websiteUrl: 'https://sante.exemple.test',
      sector: 'ADMINISTRATION',
      active: true,
    });
    await reply('GET', ORGANIZATIONS, page([corrected]));
    expect(root().querySelector('dialog')).toBeNull();
    expect(root().querySelector('.name')?.textContent).toBe('Ministère de la Santé');
  });

  it('garde la saisie ouverte quand le nom existe déjà', async () => {
    await open('/organismes', ORGANIZATIONS, [organization]);
    await click('Modifier');
    type('#org-name', 'Doublon');
    await click('Enregistrer', 'dialog');
    const conflict = { code: 'CONFLICT', detail: 'Un organisme du même nom existe déjà.' };
    await reply('PUT', `${ORGANIZATIONS}/o1`, conflict, 409);
    expect(root().querySelector('dialog .alert')?.textContent).toContain('existe déjà');
    expect(root().querySelector<HTMLInputElement>('#org-name')!.value).toBe('Doublon');
  });

  it("garde un organisme désactivé lorsqu'on corrige son nom", async () => {
    await open('/organismes', ORGANIZATIONS, [{ ...organization, active: false }]);
    await click('Modifier');
    await click('Enregistrer', 'dialog');
    const { body } = await reply('PUT', `${ORGANIZATIONS}/o1`, organization);
    expect(body).toMatchObject({ active: false });
    await reply('GET', ORGANIZATIONS, page([]));
  });

  it("désactive après confirmation, à partir de l'état enregistré", async () => {
    await open('/sources', SOURCES, [source]);
    await click('Désactiver');
    backend.expectNone((request) => request.method !== 'GET');
    await click('Désactiver', 'dialog');
    // Le nom a été corrigé ailleurs depuis l'affichage de la liste : il ne doit pas être écrasé.
    await reply('GET', `${SOURCES}/s1`, { ...source, name: 'Nom corrigé' });
    const disabled = { ...source, name: 'Nom corrigé', active: false };
    const { body } = await reply('PUT', `${SOURCES}/s1`, disabled);
    expect(body).toEqual({
      name: 'Nom corrigé',
      url: 'https://journal.exemple.test',
      countryId: 'bf',
      organizationId: 'o1',
      collectionAuthorized: true,
      active: false,
    });
    await reply('GET', SOURCES, page([disabled]));
    expect(root().querySelector('dialog')).toBeNull();
    expect(root().querySelector('app-active-badge')?.textContent).toBe('Désactivée');
  });

  it("annonce l'échec d'une désactivation sans fermer la fenêtre", async () => {
    await open('/sources', SOURCES, [source]);
    await click('Désactiver');
    await click('Désactiver', 'dialog');
    await reply('GET', `${SOURCES}/s1`, { code: 'NOT_FOUND', detail: 'Source introuvable.' }, 404);
    expect(root().querySelector('dialog .alert')?.textContent).toContain('Source introuvable.');
  });

  it('réactive un élément sans confirmation', async () => {
    const disabled = { ...organization, active: false };
    await open('/organismes', ORGANIZATIONS, [disabled]);
    await click('Réactiver');
    await reply('GET', `${ORGANIZATIONS}/o1`, disabled);
    const { body } = await reply('PUT', `${ORGANIZATIONS}/o1`, organization);
    expect(body).toMatchObject({ name: organization.name, active: true });
    await reply('GET', ORGANIZATIONS, page([organization]));
  });

  it("modifie une source en gardant son organisme et l'autorisation de collecte", async () => {
    await open('/sources', SOURCES, [source]);
    await click('Modifier');
    type('#source-url', 'https://jo.exemple.test');
    await click('Enregistrer', 'dialog');
    const { body } = await reply('PUT', `${SOURCES}/s1`, source);
    expect(body).toEqual({
      name: 'Journal officiel',
      url: 'https://jo.exemple.test',
      countryId: 'bf',
      organizationId: 'o1',
      collectionAuthorized: true,
      active: true,
    });
    await reply('GET', SOURCES, page([source]));
  });

  it('ajoute une catégorie avec un code tiré de son nom', async () => {
    const health = { id: 'c1', code: 'SANTE', nameFr: 'Santé', nameEn: 'Health', active: true };
    await harness.navigateByUrl('/categories');
    await reply('GET', '/api/v1/admin/countries', page([]));
    await reply('GET', '/api/v1/admin/categories', page([health]));
    expect(root().querySelector('.name')?.textContent).toBe('Santé');
    await click('Nouvelle catégorie');
    type('#category-nameFr', ' Énergie & mines ');
    type('#category-nameEn', 'Energy and mining');
    await click('Ajouter', 'dialog');
    const { body } = await reply('POST', '/api/v1/admin/categories', { ...health, id: 'c2' }, 201);
    expect(body).toEqual({
      code: 'ENERGIE_MINES',
      nameFr: 'Énergie & mines',
      nameEn: 'Energy and mining',
      active: true,
    });
    await reply('GET', '/api/v1/admin/categories', page([health]));
    expect(root().querySelector('dialog')).toBeNull();
  });

  it('modifie puis désactive une catégorie sans toucher à son code', async () => {
    const health = { id: 'c1', code: 'SANTE', nameFr: 'Santé', nameEn: 'Health', active: true };
    await harness.navigateByUrl('/categories');
    await reply('GET', '/api/v1/admin/countries', page([]));
    await reply('GET', '/api/v1/admin/categories', page([health]));
    await click('Modifier');
    type('#category-nameFr', 'Santé et social');
    await click('Enregistrer', 'dialog');
    const renamed = await reply('PUT', '/api/v1/admin/categories/c1', health);
    // Le code ne se modifie pas : il n'est pas renvoyé.
    expect(renamed.body).toEqual({ nameFr: 'Santé et social', nameEn: 'Health', active: true });
    await reply('GET', '/api/v1/admin/categories', page([health]));
    await click('Désactiver');
    backend.expectNone((request) => request.method !== 'GET');
    await click('Désactiver', 'dialog');
    await reply('GET', '/api/v1/admin/categories/c1', { ...health, nameFr: 'Nom corrigé' });
    const disabled = await reply('PUT', '/api/v1/admin/categories/c1', health);
    expect(disabled.body).toEqual({ nameFr: 'Nom corrigé', nameEn: 'Health', active: false });
    await reply('GET', '/api/v1/admin/categories', page([]));
  });

  it('tire un code valide de tout nom', () => {
    expect(codeFrom('Santé et social')).toBe('SANTE_ET_SOCIAL');
    expect(codeFrom('???')).toBe('CATEGORIE');
  });
});
