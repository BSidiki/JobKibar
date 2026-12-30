import { registerLocaleData } from '@angular/common';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import localeFr from '@angular/common/locales/fr';
import { LOCALE_ID, signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { NoticeCounts } from '../core/notices';
import { ImportPage } from './import-page';

registerLocaleData(localeFr);

const IMPORT = '/api/v1/admin/collection/notices';
const list = (names: { code: string; nameFr: string }[]) => ({
  content: names.map((name) => ({ ...name, id: name.code, nameEn: name.nameFr, active: true })),
});

describe('Import d’une liste d’offres', () => {
  let backend: HttpTestingController;
  let fixture: ComponentFixture<ImportPage>;
  const refresh = vi.fn();

  const settle = async () => {
    await new Promise((resolve) => setTimeout(resolve));
    fixture.detectChanges();
  };
  const root = () => fixture.nativeElement as HTMLElement;
  const submit = () => root().querySelector<HTMLButtonElement>('section .button.primary')!;
  const write = async (text: string) => {
    const field = root().querySelector('textarea')!;
    field.value = text;
    field.dispatchEvent(new Event('input'));
    await settle();
  };

  const nothingFound = {
    organization: null,
    similarOrganizations: [],
    newOrganization: { name: 'ALIMA', acronym: null },
    source: null,
    newSource: { name: 'a.test', url: 'https://a.test' },
  };
  /** Répond aux recherches de fiches lancées après la frappe. */
  const match = async (found: object = nothingFound) => {
    await new Promise((resolve) => setTimeout(resolve, 320));
    const requests = backend.match((r) => r.url === '/api/v1/admin/collection/references');
    requests.forEach((request) => request.flush(found));
    await settle();
    return requests.length;
  };

  beforeEach(async () => {
    refresh.mockClear();
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([]),
        { provide: LOCALE_ID, useValue: 'fr' },
        { provide: NoticeCounts, useValue: { refresh, byStatus: signal(null) } },
      ],
    });
    backend = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(ImportPage);
    fixture.detectChanges();
    await settle();
    backend
      .expectOne((r) => r.url === '/api/v1/admin/countries')
      .flush(list([{ code: 'BF', nameFr: 'Burkina Faso' }]));
    backend
      .expectOne((r) => r.url === '/api/v1/admin/categories')
      .flush(list([{ code: 'SANTE_SOCIAL', nameFr: 'Santé et action sociale' }]));
    await settle();
  });

  afterEach(() => backend.verify());

  it('crée un brouillon par offre retenue, malgré un refus, sans renvoyer ce qui est enregistré', async () => {
    await write(
      ['1', '2', '3', '4']
        .map(
          (n) =>
            `Titre : <b>Offre ${n}</b>\nPays : Burkina Faso\nAvis d'origine : https://a.test/${n}`,
        )
        .join('\n\n') + '\n\nTitre : Sans lien\nPays : Burkina Faso',
    );
    expect(submit().disabled).toBe(true);
    expect(await match()).toBe(4);
    // Le texte collé n'est jamais interprété.
    expect(root().querySelector('.choice strong')?.textContent).toBe('<b>Offre 1</b>');
    const boxes = root().querySelectorAll<HTMLInputElement>('.offers > li > .choice input');
    expect(boxes[4].disabled).toBe(true);
    boxes[3].click();
    await settle();
    expect(submit().textContent).toContain('Importer 3 offres');

    submit().click();
    const first = backend.expectOne(IMPORT);
    expect(first.request.body).toMatchObject({
      sourceUrl: 'https://a.test/1',
      countryCode: 'BF',
      type: null,
      organizationId: null,
      createOrganization: true,
      createSource: true,
    });
    first.flush({ outcome: 'CREATED', noticeId: 'n1', title: 'Offre 1' });
    await settle();
    backend.expectOne(IMPORT).flush(
      {
        code: 'VALIDATION',
        detail: 'Invalide',
        errors: [{ field: 'title', message: 'Titre refusé.' }],
      },
      { status: 400, statusText: 'Bad Request' },
    );
    await settle();
    backend.expectOne(IMPORT).flush({ outcome: 'ALREADY_KNOWN', noticeId: 'n3', title: 'Connue' });
    await settle();

    expect(root().querySelector('[role=status]')?.textContent).toContain('1 brouillon créé');
    expect(root().querySelector('[role=status]')?.textContent).toContain('1 offre déjà connue.');
    expect(root().querySelector('a[href="/avis/n1/modifier"]')).not.toBeNull();
    expect(root().querySelector('a[href="/avis/n3"]')?.textContent).toContain('Connue');
    expect(root().querySelector('.offers [role=alert]')?.textContent).toContain('Titre refusé.');
    expect(refresh).toHaveBeenCalledOnce();

    submit().click();
    const retry = backend.expectOne(IMPORT);
    expect(retry.request.body.sourceUrl).toBe('https://a.test/2');
    retry.flush({ outcome: 'CREATED', noticeId: 'n2', title: 'Offre 2' });
    await settle();
    expect(submit().disabled).toBe(true);
  });

  it('fait choisir entre un organisme proche et un nouveau, et respecte le refus de la source', async () => {
    await write("Titre : Offre\nOrganisme : ALIMA\nAvis d'origine : https://a.test/1");
    await match({
      ...nothingFound,
      similarOrganizations: [{ id: 'o1', name: 'ALIMA Burkina', detail: null }],
    });
    const select = root().querySelector<HTMLSelectElement>('.references select')!;
    expect(select.value).toBe('NONE');
    expect(root().querySelector('.choose')).not.toBeNull();
    select.value = 'o1';
    select.dispatchEvent(new Event('change'));
    root().querySelector<HTMLInputElement>('.source input')!.click();
    await settle();
    expect(root().querySelector('.choose')).toBeNull();

    submit().click();
    const request = backend.expectOne(IMPORT);
    expect(request.request.body).toMatchObject({
      organizationId: 'o1',
      createOrganization: false,
      createSource: false,
    });
    request.flush({ outcome: 'COMPLETED', noticeId: 'n1', title: 'Offre' });
    await settle();
    expect(root().querySelector('[role=status]')?.textContent).toContain('1 brouillon complété.');
  });

  it('bloque l’import et propose de réessayer si les fiches n’ont pas pu être cherchées', async () => {
    await write("Titre : Offre\nOrganisme : ALIMA\nAvis d'origine : https://a.test/1");
    await new Promise((resolve) => setTimeout(resolve, 320));
    backend
      .expectOne((r) => r.url === '/api/v1/admin/collection/references')
      .flush(null, { status: 503, statusText: 'Indisponible' });
    await settle();
    expect(submit().disabled).toBe(true);
    root().querySelector<HTMLButtonElement>('.alert button')!.click();
    await settle();
    expect(await match()).toBe(1);
    expect(submit().disabled).toBe(false);
  });

  it('garde la liste et ses résultats d’une page à l’autre, jusqu’à ce qu’on la vide', async () => {
    await write("Titre : Offre\nOrganisme : ALIMA\nAvis d'origine : https://a.test/1");
    await match();
    submit().click();
    backend.expectOne(IMPORT).flush({ outcome: 'CREATED', noticeId: 'n1', title: 'Offre' });
    await settle();

    fixture.destroy();
    fixture = TestBed.createComponent(ImportPage);
    fixture.detectChanges();
    await settle();
    expect(root().querySelector('.result')?.textContent).toContain('Brouillon créé');

    [...root().querySelectorAll('button')]
      .find(({ textContent }) => textContent?.includes('Vider la liste'))!
      .click();
    await settle();
    expect(root().querySelector('textarea')!.value).toBe('');
    expect(root().querySelector('.offers')).toBeNull();
  });

  it('signale une liste illisible', async () => {
    await write('Bonjour, voici les offres.');
    expect(root().querySelector('.alert.warning')?.textContent).toContain('Aucune offre reconnue');
  });
});
