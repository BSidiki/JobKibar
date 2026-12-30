import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { PlatformSettings } from '../core/models';
import { References } from '../core/references';
import { SETTINGS_URL, SettingsPage } from './settings-page';

const COUNTRIES = '/api/v1/admin/countries';
const settings: PlatformSettings = {
  version: 3,
  advertisingEnabled: true,
  alertEmailsEnabled: true,
  orangeMoneyEnabled: true,
  moovMoneyEnabled: true,
  corisMoneyEnabled: true,
  waveEnabled: true,
  mailConfigured: true,
  paymentProvider: 'simulateur',
};
const country = (id: string, nameFr: string, active = true) => ({
  id,
  code: id,
  nameFr,
  nameEn: nameFr,
  active,
});
const page = (content: object[]) => ({
  content,
  page: 0,
  size: 100,
  totalElements: content.length,
  totalPages: 1,
});

describe('Paramètres généraux', () => {
  let backend: HttpTestingController;
  let fixture: ComponentFixture<SettingsPage>;

  const root = () => fixture.nativeElement as HTMLElement;
  const settle = async () => {
    await new Promise((resolve) => setTimeout(resolve));
    fixture.detectChanges();
  };
  const reply = async (method: string, url: string, body: object) => {
    await settle();
    const request = backend.expectOne((r) => r.method === method && r.url === url);
    request.flush(body);
    await settle();
    return request.request;
  };
  const box = (label: string) =>
    [...root().querySelectorAll('label')]
      .find((element) => element.textContent?.includes(label))!
      .querySelector('input')!;
  const save = async () => {
    root().querySelector<HTMLElement>('button[type=submit]')!.click();
    await settle();
  };

  beforeEach(async () => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([]),
        { provide: References, useValue: { retry: () => undefined } },
      ],
    });
    backend = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(SettingsPage);
    fixture.detectChanges();
    await reply('GET', SETTINGS_URL, settings);
    await reply('GET', COUNTRIES, page([country('BF', 'Burkina Faso'), country('ML', 'Mali')]));
  });

  it("n'envoie que les réglages, et seulement s'ils ont changé", async () => {
    const submit = root().querySelector<HTMLButtonElement>('button[type=submit]')!;
    expect(submit.disabled).toBe(true);
    box('Activer les publicités').click();
    await settle();
    await save();
    const { mailConfigured, paymentProvider, ...sent } = settings;
    const { body } = await reply('PUT', SETTINGS_URL, {
      ...settings,
      version: 4,
      advertisingEnabled: false,
    });
    expect(body).toEqual({ ...sent, advertisingEnabled: false });
    expect(submit.disabled).toBe(true);
    backend.verify();
  });

  it('retire un pays, mais en garde toujours un', async () => {
    box('Burkina Faso').click();
    box('Mali').click();
    await settle();
    await save();
    expect(root().querySelector('[role=alert]')?.textContent).toContain('au moins un pays');
    backend.expectNone((request) => request.method === 'PUT');
    box('Burkina Faso').click();
    await settle();
    await save();
    const { body } = await reply('PUT', `${COUNTRIES}/ML`, country('ML', 'Mali', false));
    expect(body).toEqual({ nameFr: 'Mali', nameEn: 'Mali', active: false });
  });
});
