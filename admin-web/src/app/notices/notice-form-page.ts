import { httpResource } from '@angular/common/http';
import {
  Component,
  ElementRef,
  computed,
  effect,
  inject,
  input,
  signal,
  untracked,
} from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { ApiError, toApiError } from '../core/api-error';
import { Flash } from '../core/flash';
import { HasUnsavedChanges } from '../core/guards';
import {
  NOTICE_TYPES,
  Notice,
  NoticeLanguage,
  NoticeRequest,
  NoticeType,
  Reference,
} from '../core/models';
import { NOTICES_URL, Notices } from '../core/notices';
import { References } from '../core/references';
import { FieldError } from '../shared/field-error';
import { applyServerErrors, focusFirstError, notBlank, textOrNull, webUrl } from '../shared/forms';
import { Option, SearchSelect } from '../shared/search-select';
import { TYPE_LABELS } from './labels';
import { OrganizationDialog } from './organization-dialog';
import { SourceDialog } from './source-dialog';

/** Champs exigés par l'API avant la vérification, en plus du titre. */
const REQUIRED_FOR_REVIEW = [
  'description',
  'language',
  'organizationId',
  'countryId',
  'categoryId',
  'sourceId',
  'sourceUrl',
  'publicationDate',
] as const;

/** Saisie d'un nouvel avis, ou modification d'un avis existant si `id` est présent. */
@Component({
  selector: 'app-notice-form-page',
  imports: [
    FieldError,
    OrganizationDialog,
    ReactiveFormsModule,
    RouterLink,
    SearchSelect,
    SourceDialog,
  ],
  templateUrl: './notice-form-page.html',
  styleUrl: './notice-form-page.css',
  host: { '(window:beforeunload)': 'warnBeforeUnload($event)' },
})
export class NoticeFormPage implements HasUnsavedChanges {
  readonly id = input<string>();

  private readonly notices = inject(Notices);
  private readonly router = inject(Router);
  private readonly flash = inject(Flash);
  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef).nativeElement;
  protected readonly references = inject(References);

  /** Les noms des champs sont ceux de l'API, pour y rattacher ses messages d'erreur. */
  protected readonly form = inject(FormBuilder).group({
    title: ['', [notBlank, Validators.maxLength(300)]],
    description: ['', Validators.maxLength(50_000)],
    language: [null as NoticeLanguage | null],
    organizationId: [null as Option | null],
    countryId: [null as string | null],
    categoryId: [null as string | null],
    sourceId: [null as Option | null],
    sourceUrl: ['', [webUrl, Validators.maxLength(1000)]],
    publicationDate: [null as string | null],
    type: [null as NoticeType | null],
    deadline: [null as string | null],
    positionCount: [
      null as number | null,
      [Validators.min(1), Validators.max(2_147_483_647), Validators.pattern(/^\d+$/)],
    ],
    educationLevel: ['', Validators.maxLength(150)],
    locality: ['', Validators.maxLength(150)],
    applicationUrl: ['', [webUrl, Validators.maxLength(1000)]],
  });
  protected readonly fields = this.form.controls;

  protected readonly resource = httpResource<Notice>(() => {
    const id = this.id();
    return id ? `${NOTICES_URL}/${id}` : undefined;
  });
  protected readonly notice = computed(() =>
    this.resource.hasValue() ? this.resource.value() : null,
  );
  protected readonly loadError = computed(() => {
    const error = this.resource.error();
    return error ? toApiError(error) : null;
  });
  /** Une donnée absente du brouillon peut attendre ; elle ne peut plus être retirée ensuite. */
  protected readonly inReview = computed(() => this.notice()?.status === 'A_VERIFIER');
  protected readonly locked = computed(() => {
    const status = this.notice()?.status;
    return !!status && status !== 'BROUILLON' && status !== 'A_VERIFIER';
  });

  protected readonly types = NOTICE_TYPES.map((value) => ({ value, label: TYPE_LABELS[value] }));
  /** Un élément désactivé n'est proposé que s'il est déjà utilisé par cet avis. */
  protected readonly countries = computed(() =>
    selectable(this.references.countries(), this.notice()?.countryId),
  );
  protected readonly categories = computed(() =>
    selectable(this.references.categories(), this.notice()?.categoryId),
  );
  protected readonly searchOrganizations = (q: string) => this.references.searchOrganizations(q);
  protected readonly searchSources = (q: string) => this.references.searchSources(q);

  protected readonly pending = signal(false);
  protected readonly error = signal<ApiError | null>(null);
  protected readonly creating = signal<'organization' | 'source' | null>(null);

  constructor() {
    effect(() => {
      const notice = this.notice();
      if (notice) {
        untracked(() => this.fill(notice));
      }
    });
  }

  hasUnsavedChanges(): boolean {
    return this.form.dirty;
  }

  protected warnBeforeUnload(event: BeforeUnloadEvent): void {
    if (this.form.dirty) {
      event.preventDefault();
    }
  }

  protected created(field: 'organizationId' | 'sourceId', option: Option): void {
    this.fields[field].setValue(option);
    this.fields[field].markAsDirty();
    this.creating.set(null);
  }

  /** Remplace la saisie par la version enregistrée, après confirmation. */
  protected reload(): void {
    if (
      !this.form.dirty ||
      window.confirm('Votre saisie sera remplacée par la version enregistrée. Continuer ?')
    ) {
      this.error.set(null);
      this.resource.reload();
    }
  }

  protected async save(submitForReview = false): Promise<void> {
    if (this.pending()) {
      return;
    }
    this.error.set(null);
    this.check(submitForReview || this.inReview());
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      focusFirstError(this.host);
      return;
    }

    this.pending.set(true);
    const current = this.notice();
    const request = this.toRequest();
    try {
      const saved = await firstValueFrom(
        current
          ? this.notices.update(current.id, current.version, request)
          : this.notices.create(request),
      );
      this.form.markAsPristine();
      if (submitForReview) {
        await this.submitForReview(saved);
      } else {
        this.flash.success(current ? 'Modifications enregistrées.' : 'Brouillon enregistré.');
      }
      await this.router.navigate(['/avis', saved.id]);
    } catch (error) {
      this.showError(toApiError(error));
    } finally {
      this.pending.set(false);
    }
  }

  /** L'avis est déjà enregistré : un échec ici ne doit pas laisser croire que la saisie est perdue. */
  private async submitForReview(saved: Notice): Promise<void> {
    try {
      await firstValueFrom(this.notices.transition(saved, 'SUBMIT'));
      this.flash.success('Avis enregistré et envoyé en vérification.');
    } catch (error) {
      this.flash.error(
        `Avis enregistré, mais pas envoyé en vérification : ${toApiError(error).message}`,
      );
    }
  }

  private check(complete: boolean): void {
    // Réévalue les règles propres à chaque champ, ce qui efface aussi les erreurs du serveur.
    Object.values(this.fields).forEach((control) => control.updateValueAndValidity());
    if (complete) {
      for (const name of REQUIRED_FOR_REVIEW) {
        const { value } = this.fields[name];
        if (typeof value === 'string' ? !value.trim() : !value) {
          this.fields[name].setErrors({ required: true });
        }
      }
    }
    const { publicationDate, deadline } = this.fields;
    if (publicationDate.value && deadline.value && deadline.value < publicationDate.value) {
      deadline.setErrors({
        server: 'La date limite ne peut pas précéder la date de publication.',
      });
    }
  }

  private showError(error: ApiError): void {
    const unmatched = applyServerErrors(this.form, error.fields);
    this.error.set({ ...error, message: [error.message, ...unmatched].join(' ') });
    focusFirstError(this.host);
  }

  private fill(notice: Notice): void {
    this.form.reset({
      ...notice,
      organizationId: toOption(notice.organizationId, notice.organizationName),
      sourceId: toOption(notice.sourceId, notice.sourceName),
    });
  }

  private toRequest(): NoticeRequest {
    const value = this.form.getRawValue();
    return {
      title: value.title?.trim() ?? '',
      description: textOrNull(value.description),
      language: value.language,
      organizationId: value.organizationId?.id ?? null,
      countryId: value.countryId,
      categoryId: value.categoryId,
      sourceId: value.sourceId?.id ?? null,
      sourceUrl: textOrNull(value.sourceUrl),
      publicationDate: value.publicationDate || null,
      type: value.type,
      deadline: value.deadline || null,
      positionCount: value.positionCount,
      educationLevel: textOrNull(value.educationLevel),
      locality: textOrNull(value.locality),
      applicationUrl: textOrNull(value.applicationUrl),
    };
  }
}

function toOption(id: string | null, label: string | null): Option | null {
  return id ? { id, label: label ?? '' } : null;
}

function selectable(references: Reference[], currentId: string | null | undefined): Reference[] {
  return references.filter((reference) => reference.active || reference.id === currentId);
}
