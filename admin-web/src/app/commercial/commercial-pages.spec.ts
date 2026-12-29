import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Component } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Router, RouterOutlet, provideRouter, withComponentInputBinding } from '@angular/router';
import { COMMERCIAL_URL, PAYMENTS_URL } from '../core/commercial';
import { CommercialReport, Payment } from '../core/models';
import { toCsv } from '../shared/save-file';
import { changeText } from '../shared/stat-card';
import { PaymentListPage } from './payment-list-page';
import { periodOf, revenuePoints } from './period';
import { StatisticsPage, reportRows } from './statistics-page';

const report: CommercialReport = {
  from: '2026-12-01',
  to: '2026-12-29',
  subscribers: { total: 4, previous: 2 },
  payments: { total: 3, previous: 0 },
  candidates: { total: 12, previous: 10 },
  advertisers: { total: 1, previous: 1 },
  runningCampaigns: { total: 1, previous: 0 },
  revenue: { premium: 3000, campaigns: 9000 },
  previousRevenue: { premium: 1500, campaigns: 0 },
  revenueSeries: [
    { start: '2026-12-01', premium: 1000, campaigns: 9000 },
    { start: '2026-12-02', premium: 2000, campaigns: 0 },
  ],
  subscribersByPlan: [{ plan: '3 mois', count: 4 }],
  salesByPlan: [{ plan: '3 mois', count: 3, amount: 3000 }],
  paymentsByMethod: [{ method: 'ORANGE_MONEY', count: 3, amount: 3000 }],
  paymentsByStatus: [{ status: 'CONFIRME', count: 3 }],
  campaignsByState: [{ state: 'EN_COURS', count: 1 }],
  audience: { views: 200, clicks: 5 },
  previousAudience: { views: 0, clicks: 0 },
  placements: [{ placement: 'LISTE', running: 1, views: 200, clicks: 5 }],
  candidatesByMonth: [{ month: '2026-12', count: 12 }],
};
const payment: Payment = {
  reference: 'JK-PAY-1',
  buyerName: null,
  buyerEmail: null,
  method: 'ORANGE_MONEY',
  amount: 1200,
  plan: '3 mois',
  status: 'CONFIRME',
  simulated: true,
  createdAt: '2026-12-20T10:00:00Z',
} as Payment;

@Component({ imports: [RouterOutlet], template: '<router-outlet />' })
class Host {}

describe('Chiffres commerciaux', () => {
  it('calcule les périodes en jours entiers', () => {
    const now = new Date('2027-01-31T23:30:00Z');
    expect(periodOf(undefined, now)).toEqual({ from: '2027-01-01', to: '2027-01-31' });
    expect(periodOf('inconnue', now)).toEqual(periodOf('mois', now));
    expect(periodOf('mois-dernier', now)).toEqual({ from: '2026-12-01', to: '2026-12-31' });
    expect(periodOf('30-jours', now)).toEqual({ from: '2027-01-02', to: '2027-01-31' });
    expect(periodOf('6-mois', now)).toEqual({ from: '2026-08-01', to: '2027-01-31' });
    expect(periodOf('12-mois', now)).toEqual({ from: '2026-02-01', to: '2027-01-31' });
  });

  it('nomme les jours ou les mois du graphique', () => {
    const premium = ({ premium }: { premium: number }) => premium;
    const days = revenuePoints(report, premium);
    expect(days.map(({ value }) => value)).toEqual([1000, 2000]);
    expect(days.at(-1)!.label).toBe('02 déc.');
    const months = revenuePoints(
      {
        ...report,
        revenueSeries: [
          { start: '2026-11-01', premium: 1, campaigns: 0 },
          { start: '2026-12-01', premium: 2, campaigns: 0 },
        ],
      },
      premium,
    );
    expect(months.map(({ label }) => label)).toEqual(['Nov.', 'Déc.']);
    expect(revenuePoints(undefined, premium)).toEqual([]);
  });

  it('ne donne pas de pourcentage à partir de zéro', () => {
    expect(changeText(4, 2, true)).toContain('100');
    expect(changeText(4, 2, true)).toContain('%');
    expect(changeText(3, 0, true)).not.toContain('%');
  });

  it('exporte le rapport en précisant les montants convenus', () => {
    const rows = reportRows(report);
    expect(rows.every((row) => row.length === 4)).toBe(true);
    expect(rows).toContainEqual(['Paiements', 'Montant reçu, Orange Money (F CFA)', 3000, '']);
    expect(rows).toContainEqual(['Revenus', 'Campagnes, montants convenus (F CFA)', 9000, 0]);
  });
});

describe('Pages commerciales', () => {
  let backend: HttpTestingController;
  let fixture: ComponentFixture<Host>;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter(
          [
            { path: 'paiements', component: PaymentListPage },
            { path: 'statistiques', component: StatisticsPage },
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
  const open = async (url: string) => {
    await TestBed.inject(Router).navigateByUrl(url);
    await settle();
  };

  it('filtre les paiements et exporte la même sélection', async () => {
    await open('/paiements?statut=CONFIRME&moyen=ORANGE_MONEY&periode=30-jours&page=2');
    const list = backend.expectOne((r) => r.url === PAYMENTS_URL);
    const period = periodOf('30-jours');
    expect(list.request.params.get('status')).toBe('CONFIRME');
    expect(list.request.params.get('method')).toBe('ORANGE_MONEY');
    expect(list.request.params.get('from')).toBe(period.from);
    expect(list.request.params.get('page')).toBe('1');
    list.flush({ content: [payment], page: 1, size: 20, totalElements: 21, totalPages: 2 });
    await settle();
    expect(root().textContent).toContain('Compte supprimé');
    expect(root().textContent).toContain('Simulé');
    expect(root().textContent).toContain('Réussi');

    URL.createObjectURL = vi.fn(() => 'blob:x');
    URL.revokeObjectURL = vi.fn();
    vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(() => undefined);
    [...root().querySelectorAll('button')]
      .find((item) => item.textContent?.trim() === 'Exporter')!
      .click();
    const file = backend.expectOne((r) => r.url === `${PAYMENTS_URL}/export`);
    expect(file.request.params.get('status')).toBe('CONFIRME');
    expect(file.request.params.has('page')).toBe(false);
    file.flush(new Blob(['x']));
    await settle();
    expect(URL.createObjectURL).toHaveBeenCalledOnce();
  });

  it('garde la période d’un onglet à l’autre des statistiques', async () => {
    await open('/statistiques?periode=mois-dernier&onglet=paiements');
    const request = backend.expectOne((r) => r.url === COMMERCIAL_URL);
    expect(request.request.params.get('to')).toBe(periodOf('mois-dernier').to);
    request.flush(report);
    await settle();
    expect(root().textContent).toContain('Orange Money');
    const tab = [...root().querySelectorAll('a')].find(
      (link) => link.textContent?.trim() === 'Publicités',
    )!;
    expect(tab.getAttribute('href')).toBe('/statistiques?onglet=publicites&periode=mois-dernier');
    // Le même rapport sert à tous les onglets : aucun nouvel appel.
    await open(tab.getAttribute('href')!);
    expect(root().textContent).toContain('2,5 %');
  });
});

describe('Tableau exporté', () => {
  it('neutralise les formules des tableurs', async () => {
    const reader = new FileReader();
    const text = await new Promise((resolve) => {
      reader.onload = () => resolve(reader.result);
      reader.readAsText(toCsv([['=1+1', 'a "b"', 3]]));
    });
    expect(text).toContain(`"'=1+1";"a ""b""";3`);
  });
});
