import { Component, ElementRef, afterNextRender, input, output, viewChild } from '@angular/core';

/** Fenêtre de dialogue native, ouverte tant que le composant est affiché. Échap demande la fermeture. */
@Component({
  selector: 'app-modal',
  template: `
    <dialog
      #dialog
      aria-labelledby="modal-title"
      (cancel)="onCancel($event)"
      (close)="closed.emit()"
    >
      <h2 id="modal-title">{{ heading() }}</h2>
      <ng-content />
    </dialog>
  `,
  styles: `
    dialog {
      width: min(32rem, calc(100vw - 2rem));
      padding: 1.5rem;
      border: 0;
      border-radius: 12px;
      color: inherit;
      background: var(--surface);
      box-shadow: 0 24px 64px rgb(20 35 30 / 30%);
      overflow: visible;
    }
    dialog::backdrop {
      background: rgb(20 35 30 / 45%);
    }
    h2 {
      margin: 0 0 0.75rem;
      font-size: 1.2rem;
    }
  `,
})
export class Modal {
  readonly heading = input.required<string>();
  readonly closed = output<void>();
  private readonly dialog = viewChild.required<ElementRef<HTMLDialogElement>>('dialog');

  constructor() {
    afterNextRender(() => this.dialog().nativeElement.showModal());
  }

  protected onCancel(event: Event): void {
    // La fermeture appartient au parent, qui retire le composant. Si le navigateur ferme malgré tout
    // la fenêtre (Échap répété), l'événement close prévient aussi le parent.
    event.preventDefault();
    this.closed.emit();
  }
}
