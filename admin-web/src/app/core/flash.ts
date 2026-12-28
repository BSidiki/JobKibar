import { Service, signal } from '@angular/core';

export interface FlashMessage {
  kind: 'success' | 'error';
  text: string;
}

/** Message de résultat affiché en haut de page, y compris après un changement de page. */
@Service()
export class Flash {
  readonly message = signal<FlashMessage | null>(null);

  success(text: string): void {
    this.message.set({ kind: 'success', text });
  }

  error(text: string): void {
    this.message.set({ kind: 'error', text });
  }

  clear(): void {
    this.message.set(null);
  }
}
