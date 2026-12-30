import { HttpClient, httpResource } from '@angular/common/http';
import { Component, computed, inject, linkedSignal, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { toApiError } from '../core/api-error';
import { Flash } from '../core/flash';
import { Page, PlatformSettings, Reference } from '../core/models';
import { References } from '../core/references';
import { MethodBadge } from '../commercial/method-badge';
import { Flag } from '../shared/flag';
import { Icon } from '../shared/icon';
import { Logo } from '../shared/logo';
import { PageHeader } from '../shared/page-header';

export const SETTINGS_URL = '/api/v1/admin/settings';
const COUNTRIES_URL = '/api/v1/admin/countries';

type Switch =
  | 'advertisingEnabled'
  | 'alertEmailsEnabled'
  | 'orangeMoneyEnabled'
  | 'moovMoneyEnabled'
  | 'corisMoneyEnabled'
  | 'waveEnabled';

/** Réglages qui changent réellement la plateforme. Ce qui est fixé dans le code y figure en lecture seule. */
@Component({
  selector: 'app-settings-page',
  imports: [Flag, Icon, Logo, MethodBadge, PageHeader, RouterLink],
  templateUrl: './settings-page.html',
  styleUrl: './settings-page.css',
})
export class SettingsPage {
  private readonly http = inject(HttpClient);
  private readonly flash = inject(Flash);
  private readonly references = inject(References);

  protected readonly settings = httpResource<PlatformSettings>(() => SETTINGS_URL);
  protected readonly countries = httpResource<Page<Reference>>(() => ({
    url: COUNTRIES_URL,
    params: { sort: 'nameFr', size: 100 },
  }));
  protected readonly loadError = computed(() => {
    const error = this.settings.error() ?? this.countries.error();
    return error ? toApiError(error) : null;
  });
  protected readonly methods = [
    { name: 'orangeMoneyEnabled', method: 'ORANGE_MONEY', label: 'Orange Money' },
    { name: 'moovMoneyEnabled', method: 'MOOV_MONEY', label: 'Moov Money' },
    { name: 'corisMoneyEnabled', method: 'CORIS_MONEY', label: 'Coris Money' },
    { name: 'waveEnabled', method: 'WAVE', label: 'Wave' },
  ] as const;

  /** Copies modifiées à l'écran, remises à zéro à chaque lecture. */
  protected readonly draft = linkedSignal(() =>
    this.settings.hasValue() ? this.settings.value() : null,
  );
  protected readonly active = linkedSignal<ReadonlySet<string>>(
    () =>
      new Set(
        this.countryList()
          .filter((country) => country.active)
          .map(({ id }) => id),
      ),
  );
  protected readonly countryList = computed(() =>
    this.countries.hasValue() ? this.countries.value().content : [],
  );
  private readonly changedCountries = computed(() =>
    this.countryList().filter((country) => country.active !== this.active().has(country.id)),
  );
  private readonly settingsChanged = computed(
    () =>
      this.settings.hasValue() &&
      JSON.stringify(this.settings.value()) !== JSON.stringify(this.draft()),
  );
  protected readonly dirty = computed(
    () => this.settingsChanged() || this.changedCountries().length > 0,
  );
  protected readonly saving = signal(false);
  protected readonly error = signal<string | null>(null);

  protected toggle(name: Switch): void {
    this.draft.update((draft) => draft && { ...draft, [name]: !draft[name] });
  }

  protected toggleCountry(id: string): void {
    const active = new Set(this.active());
    if (!active.delete(id)) {
      active.add(id);
    }
    this.active.set(active);
  }

  /** Annule les choix non enregistrés. */
  protected reset(): void {
    this.error.set(null);
    this.settings.reload();
    this.countries.reload();
    this.draft.set(this.settings.hasValue() ? this.settings.value() : null);
    this.active.set(
      new Set(
        this.countryList()
          .filter((country) => country.active)
          .map(({ id }) => id),
      ),
    );
  }

  protected async save(): Promise<void> {
    const draft = this.draft();
    if (!draft || this.saving() || !this.dirty()) {
      return;
    }
    if (!this.active().size) {
      this.error.set('Gardez au moins un pays couvert.');
      return;
    }
    this.saving.set(true);
    this.error.set(null);
    try {
      if (this.settingsChanged()) {
        const { mailConfigured, paymentProvider, ...request } = draft;
        this.settings.set(
          await firstValueFrom(this.http.put<PlatformSettings>(SETTINGS_URL, request)),
        );
      }
      const changed = this.changedCountries();
      for (const { id, nameFr, nameEn, active } of changed) {
        await firstValueFrom(
          this.http.put(`${COUNTRIES_URL}/${id}`, { nameFr, nameEn, active: !active }),
        );
      }
      if (changed.length) {
        this.countries.reload();
        this.references.retry();
      }
      this.flash.success('Paramètres enregistrés.');
    } catch (error) {
      this.error.set(toApiError(error).message);
    } finally {
      this.saving.set(false);
    }
  }
}
