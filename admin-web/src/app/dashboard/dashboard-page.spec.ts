import { registerLocaleData } from '@angular/common';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import localeFr from '@angular/common/locales/fr';
import { LOCALE_ID, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { DEPOSITS_URL } from '../core/deposits';
import { Dashboard } from '../core/models';
import { Session } from '../core/session';
import { DashboardPage } from './dashboard-page';

registerLocaleData(localeFr);

const figures: Dashboard = {
  publishedNotices: { total: 1248, thirtyDaysAgo: 1114 },
  candidates: { total: 3, thirtyDaysAgo: 0 },
  organizations: { total: 5, thirtyDaysAgo: 5 },
  premiumSubscribers: { total: 9, thirtyDaysAgo: 10 },
  publishedByMonth: [
    { month: '2026-11', count: 1000 },
    { month: '2026-12', count: 1248 },
  ],
  publishedByCountry: [
    { countryCode: 'BF', countryName: 'Burkina Faso', count: 624 },
    { countryCode: 'ML', countryName: 'Mali', count: 624 },
    { countryCode: 'NE', countryName: 'Niger', count: 0 },
  ],
};

describe('Tableau de bord', () => {
  const show = (canManagePremium: boolean) => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([]),
        { provide: LOCALE_ID, useValue: 'fr' },
        { provide: Session, useValue: { canManagePremium: signal(canManagePremium) } },
      ],
    });
    const fixture = TestBed.createComponent(DashboardPage);
    fixture.detectChanges();
    return fixture;
  };

  it('signale les dépôts à vérifier à qui peut les valider', async () => {
    const fixture = show(true);
    const backend = TestBed.inject(HttpTestingController);
    backend.expectOne('/api/v1/admin/dashboard').flush(figures);
    backend
      .expectOne((request) => request.url === DEPOSITS_URL)
      .flush({ content: [], page: 0, size: 1, totalElements: 2, totalPages: 2 });
    await new Promise((resolve) => setTimeout(resolve));
    fixture.detectChanges();
    const link = (fixture.nativeElement as HTMLElement).querySelector('a[href="/depots"]');
    expect(link?.textContent).toBe('2 dépôts Premium à vérifier');
  });

  it("affiche les chiffres de l'API et leur évolution, sans division par zéro", async () => {
    const fixture = show(false);
    TestBed.inject(HttpTestingController).expectNone((request) => request.url === DEPOSITS_URL);
    TestBed.inject(HttpTestingController).expectOne('/api/v1/admin/dashboard').flush(figures);
    await new Promise((resolve) => setTimeout(resolve));
    fixture.detectChanges();

    const root = fixture.nativeElement as HTMLElement;
    const trends = [...root.querySelectorAll('.trend')].map((item) => item.firstChild?.textContent);
    expect(trends.map((text) => text?.trim())).toEqual(['+12 %', '+3', '= 0', '−10 %']);
    const shares = [...root.querySelectorAll('app-donut-chart li strong')];
    expect(shares.map((item) => item.textContent)).toEqual(['50 %', '50 %', '0 %']);
    expect(root.querySelector('app-area-chart svg')?.getAttribute('aria-label')).toContain(
      'novembre 2026',
    );
  });
});
