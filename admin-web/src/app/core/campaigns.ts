import { HttpClient, HttpParams, httpResource } from '@angular/common/http';
import { Service, computed, inject } from '@angular/core';
import { Observable, map } from 'rxjs';
import { Option } from '../shared/search-select';
import {
  Advertiser,
  AdvertiserRequest,
  Campaign,
  CampaignRequest,
  Page,
  Reference,
} from './models';

export const ADVERTISERS_URL = '/api/v1/admin/advertisers';
export const CAMPAIGNS_URL = '/api/v1/admin/campaigns';
export const PUBLIC_COUNTRIES_URL = '/api/v1/public/countries';

/** Même limite que le backend. */
export const MAX_IMAGE_SIZE = 500 * 1024;

type CampaignVersion = Pick<Campaign, 'id' | 'version'>;

/** Annonceurs et campagnes publicitaires. */
@Service()
export class Campaigns {
  private readonly http = inject(HttpClient);
  /** Liste publique : un administrateur commercial n'a pas accès aux référentiels d'administration. */
  private readonly countryPage = httpResource<Page<Pick<Reference, 'code' | 'nameFr'>>>(() => ({
    url: PUBLIC_COUNTRIES_URL,
    params: { size: 100 },
  }));

  readonly countries = computed(() =>
    this.countryPage.hasValue() ? this.countryPage.value().content : [],
  );
  readonly countriesFailed = computed(() => !!this.countryPage.error());

  retryCountries(): void {
    this.countryPage.reload();
  }

  countryNames(codes: string[]): string {
    return codes
      .map((code) => this.countries().find((country) => country.code === code)?.nameFr ?? code)
      .join(', ');
  }

  searchAdvertisers(q: string): Observable<Option[]> {
    return this.http
      .get<Page<Advertiser>>(ADVERTISERS_URL, { params: { size: 10, sort: 'name', q } })
      .pipe(map((page) => page.content.map(advertiserOption)));
  }

  /** Crée l'annonceur, ou le modifie si `id` est donné. */
  saveAdvertiser(request: AdvertiserRequest, id?: string): Observable<Advertiser> {
    return id
      ? this.http.put<Advertiser>(`${ADVERTISERS_URL}/${id}`, request)
      : this.http.post<Advertiser>(ADVERTISERS_URL, request);
  }

  /** Crée un brouillon, ou modifie la campagne `current`. */
  save(request: CampaignRequest, current?: CampaignVersion | null): Observable<Campaign> {
    return current
      ? this.http.put<Campaign>(`${CAMPAIGNS_URL}/${current.id}`, {
          ...request,
          version: current.version,
        })
      : this.http.post<Campaign>(CAMPAIGNS_URL, request);
  }

  setActive({ id, version }: CampaignVersion, active: boolean): Observable<Campaign> {
    return this.http.post<Campaign>(`${CAMPAIGNS_URL}/${id}/activation`, { active, version });
  }

  setImage({ id, version }: CampaignVersion, file: File): Observable<Campaign> {
    const form = new FormData();
    form.set('version', String(version));
    form.set('file', file);
    return this.http.post<Campaign>(`${CAMPAIGNS_URL}/${id}/image`, form);
  }

  removeImage({ id, version }: CampaignVersion): Observable<Campaign> {
    const params = new HttpParams().set('version', version);
    return this.http.delete<Campaign>(`${CAMPAIGNS_URL}/${id}/image`, { params });
  }
}

export function advertiserOption({ id, name, contactName }: Advertiser): Option {
  return { id, label: name, detail: contactName ?? undefined };
}
