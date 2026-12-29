import { DatePipe } from '@angular/common';
import { httpResource } from '@angular/common/http';
import { Component, computed, inject, input, linkedSignal, output, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { ApiError, toApiError } from '../core/api-error';
import { Documents, MAX_DOCUMENTS, MAX_DOCUMENT_SIZE, documentsUrl } from '../core/documents';
import { Flash } from '../core/flash';
import { DOCUMENT_KINDS, DocumentKind, Notice, NoticeDocument } from '../core/models';
import { ConfirmDialog } from '../shared/confirm-dialog';
import { Icon } from '../shared/icon';

const KIND_LABELS: Record<DocumentKind, string> = {
  AVIS_ORIGINAL: "Avis d'origine",
  PIECE_JOINTE: 'Pièce jointe',
};

/** PDF d'origine d'un avis : lecture, ajout et retrait. */
@Component({
  selector: 'app-notice-documents',
  imports: [ConfirmDialog, DatePipe, Icon],
  templateUrl: './notice-documents.html',
  styleUrls: ['../shared/list.css', './notice-documents.css'],
})
export class NoticeDocuments {
  readonly notice = input.required<Notice>();
  /** Aux statuts où l'avis se modifie. */
  readonly editable = input(false);
  /** L'avis a une nouvelle version, ou celle affichée est périmée : le parent doit le recharger. */
  readonly changed = output<void>();

  private readonly service = inject(Documents);
  private readonly flash = inject(Flash);
  protected readonly kinds = DOCUMENT_KINDS;
  protected readonly kindLabels = KIND_LABELS;
  protected readonly max = MAX_DOCUMENTS;

  /** Relu à chaque nouvelle version de l'avis. */
  protected readonly resource = httpResource<NoticeDocument[]>(() =>
    documentsUrl(this.notice().id),
  );
  readonly documents = computed(() => (this.resource.hasValue() ? this.resource.value() : null));
  protected readonly kind = linkedSignal<DocumentKind>(() =>
    this.documents()?.some((document) => document.kind === 'AVIS_ORIGINAL')
      ? 'PIECE_JOINTE'
      : 'AVIS_ORIGINAL',
  );
  protected readonly file = signal<File | null>(null);
  protected readonly fileError = computed(() => {
    const file = this.file();
    if (!file) {
      return null;
    }
    if (!file.name.toLowerCase().endsWith('.pdf')) {
      return 'Choisissez un fichier PDF.';
    }
    return file.size > MAX_DOCUMENT_SIZE
      ? `Ce fichier fait ${formatSize(file.size)}. La limite est de 10 Mo.`
      : null;
  });
  protected readonly dragging = signal(false);
  protected readonly removing = signal<NoticeDocument | null>(null);
  protected readonly pending = signal(false);
  protected readonly error = signal<ApiError | null>(null);
  protected readonly removeError = signal<string | null>(null);
  protected readonly formatSize = formatSize;

  protected choose(files: FileList | null | undefined): void {
    this.error.set(null);
    this.file.set(files?.[0] ?? null);
  }

  protected drop(event: DragEvent, input: HTMLInputElement): void {
    event.preventDefault();
    this.dragging.set(false);
    // Le fichier déposé remplace celui choisi avec le champ.
    input.value = '';
    this.choose(event.dataTransfer?.files);
  }

  protected async add(input: HTMLInputElement): Promise<void> {
    const file = this.file();
    if (!file || this.fileError() || this.pending()) {
      return;
    }
    this.pending.set(true);
    this.error.set(null);
    try {
      await firstValueFrom(this.service.add(this.notice(), file, this.kind()));
      input.value = '';
      this.file.set(null);
      this.flash.success('PDF joint à l’avis.');
      this.changed.emit();
    } catch (error) {
      this.error.set(toApiError(error));
    } finally {
      this.pending.set(false);
    }
  }

  protected async remove(document: NoticeDocument): Promise<void> {
    if (this.pending()) {
      return;
    }
    this.pending.set(true);
    this.removeError.set(null);
    try {
      await firstValueFrom(this.service.remove(this.notice(), document.id));
      this.removing.set(null);
      this.flash.success('PDF retiré de l’avis.');
      this.changed.emit();
    } catch (error) {
      this.removeError.set(toApiError(error).message);
    } finally {
      this.pending.set(false);
    }
  }

  async download(item: NoticeDocument): Promise<void> {
    this.error.set(null);
    try {
      const content = await firstValueFrom(this.service.content(this.notice().id, item.id));
      const link = document.createElement('a');
      link.href = URL.createObjectURL(content);
      link.download = item.fileName;
      link.click();
      // Laisse au navigateur le temps de lire le contenu.
      setTimeout(() => URL.revokeObjectURL(link.href), 60_000);
    } catch {
      this.error.set({
        code: 'DOWNLOAD',
        message: 'Ce PDF n’a pas pu être téléchargé. Réessayez dans un instant.',
        fields: {},
      });
    }
  }

  protected askRemoval(document: NoticeDocument): void {
    this.removeError.set(null);
    this.removing.set(document);
  }

  protected reload(): void {
    this.error.set(null);
    this.changed.emit();
  }
}

export function formatSize(bytes: number): string {
  const kilobytes = bytes / 1024;
  return kilobytes < 1024
    ? `${Math.max(1, Math.round(kilobytes))} Ko`
    : `${(kilobytes / 1024).toFixed(1).replace('.', ',')} Mo`;
}
