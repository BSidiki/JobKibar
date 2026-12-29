import { HttpClient, httpResource } from '@angular/common/http';
import { Service, computed, inject } from '@angular/core';
import { Observable, map, switchMap } from 'rxjs';
import { Option } from '../shared/search-select';
import {
  CategoryRequest,
  Organization,
  OrganizationRequest,
  Page,
  Reference,
  Source,
  SourceRequest,
} from './models';

export const ORGANIZATIONS_URL = '/api/v1/admin/organizations';
export const SOURCES_URL = '/api/v1/admin/sources';
export const CATEGORIES_URL = '/api/v1/admin/categories';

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
    url: CATEGORIES_URL,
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
      .get<Page<Organization>>(ORGANIZATIONS_URL, { params: { ...SUGGESTIONS, q } })
      .pipe(map((page) => page.content.map(organizationOption)));
  }

  searchSources(q: string): Observable<Option[]> {
    return this.http
      .get<Page<Source>>(SOURCES_URL, { params: { ...SUGGESTIONS, q } })
      .pipe(map((page) => page.content.map(sourceOption)));
  }

  /** Crée l'organisme, ou le modifie si `id` est donné. */
  saveOrganization(request: OrganizationRequest, id?: string): Observable<Organization> {
    return this.save(ORGANIZATIONS_URL, request, id);
  }

  /** Crée la source, ou la modifie si `id` est donné. */
  saveSource(request: SourceRequest, id?: string): Observable<Source> {
    return this.save(SOURCES_URL, request, id);
  }

  /** Crée la catégorie, ou la modifie si `id` est donné. Le code ne change plus après la création. */
  saveCategory({ code, ...names }: CategoryRequest, id?: string): Observable<Reference> {
    return this.save(CATEGORIES_URL, id ? names : { code, ...names }, id);
  }

  /** Relit la catégorie avant l'envoi : l'API remplace tous les champs, et la liste affichée peut dater. */
  setCategoryActive(id: string, active: boolean): Observable<Reference> {
    return this.http
      .get<Reference>(`${CATEGORIES_URL}/${id}`)
      .pipe(
        switchMap(({ code, nameFr, nameEn }) =>
          this.saveCategory({ code, nameFr, nameEn, active }, id),
        ),
      );
  }

  reloadCategories(): void {
    this.categoryPage.reload();
  }

  /** Relit l'organisme avant l'envoi : l'API remplace tous les champs, et la liste affichée peut dater. */
  setOrganizationActive(id: string, active: boolean): Observable<Organization> {
    return this.http
      .get<Organization>(`${ORGANIZATIONS_URL}/${id}`)
      .pipe(
        switchMap(({ name, acronym, countryId, websiteUrl, sector }) =>
          this.saveOrganization({ name, acronym, countryId, websiteUrl, sector, active }, id),
        ),
      );
  }

  /** Relit la source avant l'envoi, pour la même raison. */
  setSourceActive(id: string, active: boolean): Observable<Source> {
    return this.http
      .get<Source>(`${SOURCES_URL}/${id}`)
      .pipe(
        switchMap(({ name, url, countryId, organizationId, collectionAuthorized }) =>
          this.saveSource(
            { name, url, countryId, organizationId, collectionAuthorized, active },
            id,
          ),
        ),
      );
  }

  private save<T>(url: string, request: object, id?: string): Observable<T> {
    return id ? this.http.put<T>(`${url}/${id}`, request) : this.http.post<T>(url, request);
  }
}

/** Un élément désactivé n'est proposé que s'il est déjà utilisé. */
export function selectable(
  references: Reference[],
  currentId: string | null | undefined,
): Reference[] {
  return references.filter((reference) => reference.active || reference.id === currentId);
}

function nameOf(references: Reference[], code: string | null): string | null {
  return references.find((reference) => reference.code === code)?.nameFr ?? code;
}

export function organizationOption({ id, name, acronym, countryCode }: Organization): Option {
  return { id, label: name, detail: [acronym, countryCode].filter(Boolean).join(' · ') };
}

export function sourceOption({ id, name, url }: Source): Option {
  return { id, label: name, detail: url };
}
