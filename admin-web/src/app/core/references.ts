import { HttpClient, httpResource } from '@angular/common/http';
import { Service, computed, inject } from '@angular/core';
import { Observable, map } from 'rxjs';
import { Option } from '../shared/search-select';
import {
  Organization,
  OrganizationRequest,
  Page,
  Reference,
  Source,
  SourceRequest,
} from './models';

const ALL = { size: 100, sort: 'nameFr' };
const SUGGESTIONS = { size: 10, sort: 'name', active: true };

/** Pays, catégories, organismes et sources. */
@Service()
export class References {
  private readonly http = inject(HttpClient);
  private readonly countryPage = httpResource<Page<Reference>>(() => ({
    url: '/api/v1/admin/countries',
    params: ALL,
  }));
  private readonly categoryPage = httpResource<Page<Reference>>(() => ({
    url: '/api/v1/admin/categories',
    params: ALL,
  }));

  readonly countries = computed(() =>
    this.countryPage.hasValue() ? this.countryPage.value().content : [],
  );
  readonly categories = computed(() =>
    this.categoryPage.hasValue() ? this.categoryPage.value().content : [],
  );
  readonly failed = computed(() => !!this.countryPage.error() || !!this.categoryPage.error());

  /** Relance uniquement ce qui a échoué. */
  retry(): void {
    if (this.countryPage.error()) {
      this.countryPage.reload();
    }
    if (this.categoryPage.error()) {
      this.categoryPage.reload();
    }
  }

  countryName(code: string | null): string | null {
    return nameOf(this.countries(), code);
  }

  categoryName(code: string | null): string | null {
    return nameOf(this.categories(), code);
  }

  searchOrganizations(q: string): Observable<Option[]> {
    return this.http
      .get<Page<Organization>>('/api/v1/admin/organizations', { params: { ...SUGGESTIONS, q } })
      .pipe(map((page) => page.content.map(organizationOption)));
  }

  searchSources(q: string): Observable<Option[]> {
    return this.http
      .get<Page<Source>>('/api/v1/admin/sources', { params: { ...SUGGESTIONS, q } })
      .pipe(map((page) => page.content.map(sourceOption)));
  }

  createOrganization(request: OrganizationRequest): Observable<Option> {
    return this.http
      .post<Organization>('/api/v1/admin/organizations', request)
      .pipe(map(organizationOption));
  }

  createSource(request: SourceRequest): Observable<Option> {
    return this.http.post<Source>('/api/v1/admin/sources', request).pipe(map(sourceOption));
  }
}

function nameOf(references: Reference[], code: string | null): string | null {
  return references.find((reference) => reference.code === code)?.nameFr ?? code;
}

function organizationOption({ id, name, acronym, countryCode }: Organization): Option {
  return { id, label: name, detail: [acronym, countryCode].filter(Boolean).join(' · ') };
}

function sourceOption({ id, name, url }: Source): Option {
  return { id, label: name, detail: url };
}
