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
import { Notice, Translation } from '../core/models';
import { NOTICES_URL, Notices, translationUrl } from '../core/notices';
import { FieldError } from '../shared/field-error';
import { applyServerErrors, focusFirstError, notBlank } from '../shared/forms';
import { PageHeader } from '../shared/page-header';
import { LANGUAGE_LABELS } from './labels';

/** Saisie de la traduction d'un avis, à côté du texte original. */
@Component({
  selector: 'app-translation-form-page',
  imports: [PageHeader, FieldError, ReactiveFormsModule, RouterLink],
  templateUrl: './translation-form-page.html',
  styleUrl: './translation-form-page.css',
  host: { '(window:beforeunload)': 'warnBeforeUnload($event)' },
})
export class TranslationFormPage implements HasUnsavedChanges {
  readonly id = input.required<string>();

  private readonly notices = inject(Notices);
  private readonly router = inject(Router);
  private readonly flash = inject(Flash);
  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef).nativeElement;
  protected readonly languageLabels = LANGUAGE_LABELS;

  /** Les noms des champs sont ceux de l'API. La relecture est à confirmer à chaque enregistrement. */
  protected readonly form = inject(FormBuilder).nonNullable.group({
    title: ['', [notBlank, Validators.maxLength(300)]],
    description: ['', [notBlank, Validators.maxLength(50_000)]],
    verified: [false],
  });
  protected readonly fields = this.form.controls;

  // La traduction d'abord : si l'original change entre les deux lectures, son empreinte est déjà
  // périmée et l'API refuse l'enregistrement.
  protected readonly translationResource = httpResource<Translation>(() =>
    translationUrl(this.id()),
  );
  protected readonly translation = computed(() =>
    this.translationResource.hasValue() ? this.translationResource.value() : null,
  );
  protected readonly noticeResource = httpResource<Notice>(() =>
    this.translation() ? `${NOTICES_URL}/${this.id()}` : undefined,
  );
  protected readonly notice = computed(() =>
    this.noticeResource.hasValue() ? this.noticeResource.value() : null,
  );
  protected readonly loadError = computed(() => {
    const error = this.translationResource.error() ?? this.noticeResource.error();
    return error ? toApiError(error) : null;
  });

  protected readonly pending = signal(false);
  protected readonly error = signal<ApiError | null>(null);

  constructor() {
    effect(() => {
      const translation = this.translation();
      if (translation) {
        untracked(() =>
          this.form.reset({
            title: translation.title ?? '',
            description: translation.description ?? '',
          }),
        );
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

  /** Remplace la saisie par la version enregistrée, après confirmation. */
  protected reload(): void {
    if (
      !this.form.dirty ||
      window.confirm('Votre saisie sera remplacée par la version enregistrée. Continuer ?')
    ) {
      this.error.set(null);
      this.translationResource.reload();
    }
  }

  protected async save(): Promise<void> {
    const current = this.translation();
    if (this.pending() || !current?.originalFingerprint) {
      return;
    }
    this.error.set(null);
    // Efface les erreurs du serveur et réévalue les règles de chaque champ.
    Object.values(this.fields).forEach((control) => control.updateValueAndValidity());
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      focusFirstError(this.host);
      return;
    }
    this.pending.set(true);
    const { title, description, verified } = this.form.getRawValue();
    try {
      await firstValueFrom(
        this.notices.saveTranslation(this.id(), {
          title: title.trim(),
          description: description.trim(),
          verified,
          originalFingerprint: current.originalFingerprint,
          version: current.version,
        }),
      );
      this.form.markAsPristine();
      this.flash.success(
        verified
          ? 'Traduction enregistrée et validée.'
          : 'Traduction enregistrée. Le public ne la voit pas encore.',
      );
      await this.router.navigate(['/avis', this.id()]);
    } catch (error) {
      const failure = toApiError(error);
      const unmatched = applyServerErrors(this.form, failure.fields);
      this.error.set({ ...failure, message: [failure.message, ...unmatched].join(' ') });
      focusFirstError(this.host);
    } finally {
      this.pending.set(false);
    }
  }
}
