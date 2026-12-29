import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { PremiumPlan } from '../core/models';
import { PLANS_URL } from '../core/premium';
import { PlanListPage } from './plan-list-page';

const monthly: PremiumPlan = {
  id: 'p1',
  nameFr: 'Un mois',
  nameEn: 'One month',
  durationDays: 30,
  price: 1000,
  currency: 'XOF',
  active: true,
};

describe('Page des formules Premium', () => {
  let backend: HttpTestingController;
  let fixture: ComponentFixture<PlanListPage>;

  beforeEach(async () => {
    // jsdom ne sait pas ouvrir une fenêtre de dialogue.
    HTMLDialogElement.prototype.showModal = function () {
      this.open = true;
    };
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    backend = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(PlanListPage);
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
  const list = (...content: PremiumPlan[]) =>
    reply('GET', PLANS_URL, { content, page: 0, size: 100, totalElements: 1, totalPages: 1 });
  const button = (label: string) =>
    [...root().querySelectorAll('button')].find(
      (item) => (item.getAttribute('aria-label') ?? item.textContent?.trim()) === label,
    )!;
  const fill = (name: string, value: string) => {
    const field = root().querySelector<HTMLInputElement>(`#plan-${name}`)!;
    field.value = value;
    field.dispatchEvent(new Event('input'));
  };
  const submit = () => root().querySelector('form')!.dispatchEvent(new Event('submit'));

  it('met une formule en vente, avec un prix entier', async () => {
    await list();
    expect(root().textContent).toContain('Aucune formule');
    button('Ajouter une formule').click();
    await settle();
    fill('nameFr', ' Un mois ');
    fill('nameEn', 'One month');
    fill('durationDays', '30');
    fill('price', '1000,5');
    submit();
    await settle();
    expect(root().textContent).toContain('Valeur invalide.');

    fill('price', '1000');
    submit();
    const request = await reply('POST', PLANS_URL, monthly, 201);
    expect(request.body).toEqual({
      nameFr: 'Un mois',
      nameEn: 'One month',
      durationDays: 30,
      price: 1000,
      active: true,
    });
    await list(monthly);
    expect(root().querySelector('form')).toBeNull();
    expect(root().textContent!.replace(/\s/g, ' ')).toContain('1 000 F CFA');
  });

  it('retire une formule de la vente sans changer le reste', async () => {
    await list(monthly);
    button('Retirer de la vente Un mois').click();
    const request = await reply('PUT', `${PLANS_URL}/p1`, { ...monthly, active: false });
    expect(request.body).toMatchObject({ price: 1000, durationDays: 30, active: false });
    await list({ ...monthly, active: false });
    expect(root().textContent).toContain('Retirée');
  });
});
