import { DatePipe } from '@angular/common';
import { Component, input } from '@angular/core';
import { NoticeEvent } from '../core/models';
import { STATUS_LABELS, eventLabel } from './labels';

/** Changements d'un avis, dans l'ordre reçu. */
@Component({
  selector: 'app-notice-history',
  imports: [DatePipe],
  template: `
    <ol>
      @for (event of events(); track $index) {
        <li>
          <strong>{{ eventLabel(event.action) }}</strong>
          @if (event.fromStatus && event.fromStatus !== event.toStatus) {
            <span class="muted">
              {{ statusLabels[event.fromStatus] }} → {{ statusLabels[event.toStatus] }}
            </span>
          }
          <div class="muted">
            {{ event.actorName ?? 'Automatique' }}, le
            {{ event.createdAt | date: "d MMMM y 'à' HH:mm" }}
          </div>
          @if (event.comment) {
            <p [textContent]="event.comment"></p>
          }
        </li>
      }
    </ol>
  `,
  styles: `
    ol {
      display: grid;
      gap: 1rem;
      margin: 0;
      padding: 0;
      list-style: none;
    }
    p {
      margin: 0.3rem 0 0;
      white-space: pre-wrap;
      overflow-wrap: anywhere;
    }
  `,
})
export class NoticeHistory {
  readonly events = input.required<NoticeEvent[]>();
  protected readonly statusLabels = STATUS_LABELS;
  protected readonly eventLabel = eventLabel;
}
