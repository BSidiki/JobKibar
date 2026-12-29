import { DatePipe } from '@angular/common';
import { httpResource } from '@angular/common/http';
import { Component, computed, input } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Translation } from '../core/models';
import { translationUrl } from '../core/notices';
import { LANGUAGE_LABELS, TRANSLATION_STATE_LABELS } from './labels';

/** Traduction d'un avis, telle qu'enregistrée, et accès à sa saisie. */
@Component({
  selector: 'app-notice-translation',
  imports: [DatePipe, RouterLink],
  templateUrl: './notice-translation.html',
  styleUrl: './notice-translation.css',
})
export class NoticeTranslation {
  readonly noticeId = input.required<string>();

  protected readonly languageLabels = LANGUAGE_LABELS;
  protected readonly stateLabels = TRANSLATION_STATE_LABELS;
  protected readonly resource = httpResource<Translation>(() => translationUrl(this.noticeId()));
  protected readonly translation = computed(() =>
    this.resource.hasValue() ? this.resource.value() : null,
  );
}
