import { registerLocaleData } from '@angular/common';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import localeFr from '@angular/common/locales/fr';
import { LOCALE_ID } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { Dashboard } from '../core/models';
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
  it("affiche les chiffres de l'API et leur évolution, sans division par zéro", async () => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([]),
        { provide: LOCALE_ID, useValue: 'fr' },
      ],
    });
    const fixture = TestBed.createComponent(DashboardPage);
    fixture.detectChanges();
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
