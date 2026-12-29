import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Component } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Router, RouterOutlet, provideRouter, withComponentInputBinding } from '@angular/router';
import { ADVERTISERS_URL, CAMPAIGNS_URL, PUBLIC_COUNTRIES_URL } from '../core/campaigns';
import { COMMERCIAL_URL } from '../core/commercial';
import { Campaign, Page } from '../core/models';
import { AdvertiserListPage } from './advertiser-list-page';
import { CampaignFormPage } from './campaign-form-page';
import { CampaignListPage } from './campaign-list-page';
import { CampaignPage } from './campaign-page';
import { clickRate } from './labels';

const draft: Campaign = {
  id: 'c1',
  version: 3,
  state: 'BROUILLON',
  advertiserId: 'a1',
  advertiserName: 'École Exemple',
  name: 'Rentrée',
  placement: 'LISTE',
  countries: ['BF', 'ML'],
  startDate: '2027-01-04',
  endDate: '2027-01-31',
  titleFr: 'Formation comptable',
  textFr: 'Inscriptions ouvertes.',
  titleEn: null,
  textEn: null,
  targetUrl: 'https://exemple.test/',
  price: 250000,
  image: null,
  views: 200,
  clicks: 5,
};

@Component({ imports: [RouterOutlet], template: '<router-outlet />' })
class Host {}

describe('Pages des campagnes', () => {
  let backend: HttpTestingController;
  let fixture: ComponentFixture<Host>;

  beforeEach(() => {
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
            { path: 'campagnes', component: CampaignListPage },
            { path: 'campagnes/annonceurs', component: AdvertiserListPage },
            { path: 'campagnes/nouvelle', component: CampaignFormPage },
            { path: 'campagnes/:id', component: CampaignPage },
            { path: 'campagnes/:id/modifier', component: CampaignFormPage },
          ],
          withComponentInputBinding(),
        ),
      ],
    });
    backend = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(Host);
  });

  afterEach(() => backend.verify());

  const root = () => fixture.nativeElement as HTMLElement;
  const settle = async () => {
    fixture.detectChanges();
    await new Promise((resolve) => setTimeout(resolve));
    fixture.detectChanges();
  };
  const reply = async (method: string, url: string, body: object, status = 200) => {
    await settle();
    const request = backend.expectOne((r) => r.method === method && r.url === url);
    request.flush(body, { status, statusText: String(status) });
    await settle();
    return request.request;
  };
  const page = <T>(...content: T[]): Page<T> => ({
    content,
    page: 0,
    size: 20,
    totalElements: content.length,
    totalPages: 1,
  });
  const countries = () =>
    reply(
      'GET',
      PUBLIC_COUNTRIES_URL,
      page(
        { code: 'BF', nameFr: 'Burkina Faso' },
        { code: 'ML', nameFr: 'Mali' },
        { code: 'NE', nameFr: 'Niger' },
      ),
    );
  const button = (label: string) =>
    [...root().querySelectorAll('button')].find((item) => item.textContent?.trim() === label)!;
  const fill = (id: string, value: string) => {
    const field = root().querySelector<HTMLInputElement>(`#${id}`)!;
    field.value = value;
    field.dispatchEvent(new Event('input'));
  };
  const submit = () => root().querySelector('form')!.dispatchEvent(new Event('submit'));
  const open = (url: string) => TestBed.inject(Router).navigateByUrl(url);
  const openCampaign = async (campaign: Campaign) => {
    await open('/campagnes/c1');
    await countries();
    await reply('GET', `${CAMPAIGNS_URL}/c1`, campaign);
    await reply('GET', `${CAMPAIGNS_URL}/c1/days`, [{ day: '2027-01-05', views: 200, clicks: 5 }]);
  };

  it('calcule le taux de clic', () => {
    expect(clickRate(200, 5)).toBe('2,5 %');
    expect(clickRate(0, 0)).toBe('–');
  });

  it('ajoute un annonceur avec son type et son pays', async () => {
    await open('/campagnes/annonceurs');
    await reply('GET', ADVERTISERS_URL, page());
    await reply('GET', CAMPAIGNS_URL, page());
    // Les chiffres peuvent manquer sans bloquer la liste.
    await reply('GET', COMMERCIAL_URL, { code: 'Erreur', message: 'Panne.' }, 500);
    button('Ajouter un annonceur').click();
    await countries();
    fill('advertiser-name', 'Ministère Exemple');
    for (const [id, value] of [
      ['kind', 'MINISTERE'],
      ['countryCode', 'ML'],
    ]) {
      const select = root().querySelector<HTMLSelectElement>(`#advertiser-${id}`)!;
      select.value = value;
      select.dispatchEvent(new Event('change'));
    }
    root().querySelector('dialog form')!.dispatchEvent(new Event('submit'));
    const request = await reply(
      'POST',
      ADVERTISERS_URL,
      { id: 'a2', name: 'Ministère Exemple' },
      201,
    );
    expect(request.body).toEqual({
      name: 'Ministère Exemple',
      contactName: null,
      contactPhone: null,
      contactEmail: null,
      kind: 'MINISTERE',
      countryCode: 'ML',
    });
    await reply('GET', ADVERTISERS_URL, page());
  });

  it('liste les campagnes et filtre par état', async () => {
    await open('/campagnes?etat=EN_COURS&annonceur=a1');
    await countries();
    const request = await reply('GET', CAMPAIGNS_URL, page({ ...draft, state: 'EN_COURS' }));
    expect(request.params.get('state')).toBe('EN_COURS');
    expect(request.params.get('advertiserId')).toBe('a1');
    expect(root().textContent).toContain('Rentrée');
    expect(root().textContent).toContain('Burkina Faso, Mali');
    expect(root().textContent).toContain('2,5 %');
  });

  it('refuse une saisie incomplète, puis enregistre la modification avec sa version', async () => {
    await open('/campagnes/c1/modifier');
    await countries();
    await reply('GET', `${CAMPAIGNS_URL}/c1`, draft);
    fill('titleEn', 'Accounting');
    fill('endDate', '2027-01-01');
    submit();
    await settle();
    expect(root().textContent).toContain('Renseignez le titre et le texte anglais');
    expect(root().textContent).toContain('Le dernier jour précède le premier.');

    fill('titleEn', '');
    fill('endDate', '2027-02-15');
    root().querySelectorAll<HTMLInputElement>('.choices input')[1].click();
    submit();
    const request = await reply('PUT', `${CAMPAIGNS_URL}/c1`, { ...draft, version: 4 });
    expect(request.body).toMatchObject({
      version: 3,
      advertiserId: 'a1',
      countries: ['BF'],
      endDate: '2027-02-15',
      titleEn: null,
      textEn: null,
      price: 250000,
    });
    await reply('GET', `${CAMPAIGNS_URL}/c1`, draft);
    await reply('GET', `${CAMPAIGNS_URL}/c1/days`, []);
  });

  it('choisit tous les pays pour une nouvelle campagne', async () => {
    await open('/campagnes/nouvelle');
    await countries();
    const boxes = [...root().querySelectorAll<HTMLInputElement>('.choices input')];
    expect(boxes.map((box) => box.checked)).toEqual([true, true, true]);
    boxes.forEach((box) => box.click());
    submit();
    await settle();
    expect(root().querySelector('#countries-error')!.textContent).toContain('obligatoire');
    expect(root().querySelector('#advertiserId-error')!.textContent).toContain('obligatoire');
  });

  it('met en diffusion, puis suspend après confirmation', async () => {
    await openCampaign(draft);
    expect(root().textContent!.replace(/\s/g, ' ')).toContain('250 000 F CFA');
    button('Mettre en diffusion').click();
    const started = await reply('POST', `${CAMPAIGNS_URL}/c1/activation`, {
      ...draft,
      version: 4,
      state: 'EN_COURS',
    });
    expect(started.body).toEqual({ active: true, version: 3 });
    expect(root().querySelector('app-campaign-badge')!.textContent).toBe('En cours');

    button('Suspendre').click();
    await settle();
    root().querySelector<HTMLButtonElement>('dialog .danger')!.click();
    const stopped = await reply('POST', `${CAMPAIGNS_URL}/c1/activation`, {
      ...draft,
      version: 5,
      state: 'SUSPENDUE',
    });
    expect(stopped.body).toEqual({ active: false, version: 4 });
    expect(root().querySelector('dialog')).toBeNull();
    expect(button('Reprendre la diffusion')).toBeTruthy();
  });

  it('envoie une image et montre le refus du serveur', async () => {
    await openCampaign(draft);
    const field = root().querySelector<HTMLInputElement>('#campaign-image')!;
    const choose = async (size: number) => {
      const file = new File([new Uint8Array(size)], 'bandeau.png', { type: 'image/png' });
      Object.defineProperty(field, 'files', { value: [file], configurable: true });
      field.dispatchEvent(new Event('change'));
      await settle();
    };
    await choose(600 * 1024);
    expect(root().textContent).toContain('Cette image fait 600 Ko');
    expect(button("Envoyer l'image").disabled).toBe(true);

    await choose(1024);
    root().querySelector('form.upload')!.dispatchEvent(new Event('submit'));
    const request = await reply(
      'POST',
      `${CAMPAIGNS_URL}/c1/image`,
      {
        code: 'VALIDATION_FAILED',
        detail: 'Les données envoyées sont invalides.',
        errors: [
          { field: 'file', code: 'Dimensions', message: 'Cette image fait 10 × 10 pixels.' },
        ],
      },
      400,
    );
    expect((request.body as FormData).get('version')).toBe('3');
    expect(root().querySelector('[role=alert]')!.textContent).toContain('10 × 10 pixels');
  });
});
