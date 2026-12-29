import { httpResource } from '@angular/common/http';
import {
  Component,
  ElementRef,
  computed,
  effect,
  inject,
  input,
  linkedSignal,
  signal,
  untracked,
} from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { ApiError, toApiError } from '../core/api-error';
import { Flash } from '../core/flash';
import { HasUnsavedChanges } from '../core/guards';
import { NOTICE_TYPES, Notice, NoticeLanguage, NoticeRequest, NoticeType } from '../core/models';
import { NOTICES_URL, Notices } from '../core/notices';
import { References, organizationOption, selectable, sourceOption } from '../core/references';
import { NoticeDocuments } from '../documents/notice-documents';
import { OrganizationDialog } from '../references/organization-dialog';
import { SourceDialog } from '../references/source-dialog';
import { FieldError } from '../shared/field-error';
import { applyServerErrors, focusFirstError, notBlank, textOrNull, webUrl } from '../shared/forms';
import { Icon } from '../shared/icon';
import { PageHeader } from '../shared/page-header';
import { Option, SearchSelect } from '../shared/search-select';
import { TYPE_LABELS } from './labels';

/** Champs exigés par l'API avant la validation, en plus du titre. */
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

const STEPS = ['Informations', 'Description', 'Pièces jointes', 'Publication'];
/** Étape où se trouve chaque champ. L'ordre des champs dans la page est celui des étapes. */
const STEP_OF: Record<string, number> = {
  description: 2,
  language: 2,
  applicationUrl: 2,
  sourceId: 4,
  publicationDate: 4,
  sourceUrl: 4,
};

/** Saisie en quatre étapes d'un nouvel avis, ou modification d'un avis existant si `id` est présent. */
@Component({
  selector: 'app-notice-form-page',
  imports: [
    FieldError,
    Icon,
    NoticeDocuments,
    OrganizationDialog,
    PageHeader,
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
  /** Étape demandée dans l'adresse. */
  readonly etape = input<string>();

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
  protected readonly countries = computed(() =>
    selectable(this.references.countries(), this.notice()?.countryId),
  );
  protected readonly categories = computed(() =>
    selectable(this.references.categories(), this.notice()?.categoryId),
  );
  protected readonly searchOrganizations = (q: string) => this.references.searchOrganizations(q);
  protected readonly searchSources = (q: string) => this.references.searchSources(q);

  protected readonly organizationOption = organizationOption;
  protected readonly sourceOption = sourceOption;

  protected readonly stepLabels = STEPS;
  protected readonly step = linkedSignal(() => {
    const asked = Number(this.etape());
    // Un avis jamais enregistré n'a pas encore de pièces jointes.
    return STEPS[asked - 1] && this.id() ? asked : 1;
  });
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

  protected submit(): Promise<void> {
    return this.step() < STEPS.length ? this.goTo(this.step() + 1) : this.save(!this.inReview());
  }

  /** Les pièces jointes s'attachent à un avis enregistré : la saisie l'est donc avant leur étape. */
  protected async goTo(target: number): Promise<void> {
    if (target > this.step() && !this.accept(this.inReview(), target)) {
      return;
    }
    if (target !== 3 || (this.notice() && !this.form.dirty)) {
      this.step.set(target);
      return;
    }
    if (!this.accept(this.inReview())) {
      return;
    }
    const saved = await this.persist();
    if (!saved) {
      return;
    }
    if (this.id()) {
      this.resource.set(saved);
      this.step.set(3);
    } else {
      this.flash.success('Brouillon enregistré.');
      await this.router.navigate(['/avis', saved.id, 'modifier'], {
        queryParams: { etape: 3 },
        replaceUrl: true,
      });
    }
  }

  protected async save(submitForReview = false): Promise<void> {
    if (!this.accept(submitForReview || this.inReview())) {
      return;
    }
    const current = this.notice();
    const saved = await this.persist();
    if (!saved) {
      return;
    }
    if (submitForReview) {
      await this.submitForReview(saved);
    } else {
      this.flash.success(current ? 'Modifications enregistrées.' : 'Brouillon enregistré.');
    }
    await this.router.navigate(['/avis', saved.id]);
  }

  /** Transforme les lignes choisies en liste. Le texte reste du texte simple, lisible partout. */
  protected makeList(field: HTMLTextAreaElement, numbered: boolean): void {
    const { value, selectionStart, selectionEnd } = field;
    const start = value.lastIndexOf('\n', selectionStart - 1) + 1;
    const next = value.indexOf('\n', selectionEnd);
    const end = next < 0 ? value.length : next;
    const list = value
      .slice(start, end)
      .split('\n')
      .map((line) => line.replace(/^\s*(?:[•*-]|\d+[.)])\s+/, ''))
      .map((line, index) => `${numbered ? `${index + 1}.` : '•'} ${line}`)
      .join('\n');
    this.fields.description.setValue(value.slice(0, start) + list + value.slice(end));
    this.fields.description.markAsDirty();
    field.focus();
    field.setSelectionRange(start + list.length, start + list.length);
  }

  /** Vérifie la saisie et montre la première erreur, sans regarder les étapes à partir de `before`. */
  private accept(complete: boolean, before = STEPS.length + 1): boolean {
    if (this.pending()) {
      return false;
    }
    this.error.set(null);
    this.check(complete);
    const wrong = Object.entries(this.fields).filter(
      ([name, control]) => control.invalid && stepOf(name) < before,
    );
    wrong.forEach(([, control]) => control.markAsTouched());
    this.showFirstError(wrong.map(([name]) => name));
    return !wrong.length;
  }

  private showFirstError(names: string[]): void {
    if (names.length) {
      this.step.set(Math.min(...names.map(stepOf)));
      focusFirstError(this.host);
    }
  }

  /** Enregistre la saisie ; affiche l'erreur et renvoie null si l'API la refuse. */
  private async persist(): Promise<Notice | null> {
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
      return saved;
    } catch (error) {
      this.showError(toApiError(error));
      return null;
    } finally {
      this.pending.set(false);
    }
  }

  /** L'avis est déjà enregistré : un échec ici ne doit pas laisser croire que la saisie est perdue. */
  private async submitForReview(saved: Notice): Promise<void> {
    try {
      await firstValueFrom(this.notices.transition(saved, 'SUBMIT'));
      this.flash.success('Avis enregistré et mis en validation.');
    } catch (error) {
      this.flash.error(
        `Avis enregistré, mais pas mis en validation : ${toApiError(error).message}`,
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
    this.showFirstError(Object.keys(error.fields).filter((name) => name in this.fields));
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

function stepOf(field: string): number {
  return STEP_OF[field] ?? 1;
}

function toOption(id: string | null, label: string | null): Option | null {
  return id ? { id, label: label ?? '' } : null;
}
