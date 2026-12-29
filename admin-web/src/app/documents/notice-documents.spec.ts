import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Notice, NoticeDocument } from '../core/models';
import { NoticeDocuments, formatSize } from './notice-documents';

const URL = '/api/v1/admin/notices/n1/documents';
const notice = { id: 'n1', version: 3 } as Notice;
const original: NoticeDocument = {
  addedAt: '2026-12-28T10:00:00Z',
  id: 'd1',
  kind: 'AVIS_ORIGINAL',
  fileName: '<b>avis</b>.pdf',
  size: 245_760,
};

describe("PDF d'origine", () => {
  let backend: HttpTestingController;
  let fixture: ComponentFixture<NoticeDocuments>;
  let changes: number;

  beforeEach(async () => {
    // jsdom ne sait pas ouvrir une fenêtre de dialogue.
    HTMLDialogElement.prototype.showModal = function () {
      this.open = true;
    };
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    backend = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(NoticeDocuments);
    fixture.componentRef.setInput('notice', notice);
    fixture.componentRef.setInput('editable', true);
    changes = 0;
    fixture.componentInstance.changed.subscribe(() => changes++);
  });

  const root = () => fixture.nativeElement as HTMLElement;
  const settle = async () => {
    fixture.detectChanges();
    await new Promise((resolve) => setTimeout(resolve));
    fixture.detectChanges();
  };
  const reply = async (method: string, body: object | null, status = 200, url = URL) => {
    await settle();
    const request = backend.expectOne((r) => r.method === method && r.url === url);
    request.flush(body, { status, statusText: String(status) });
    await settle();
    return request.request;
  };
  const button = (label: string, within = '') =>
    [...root().querySelectorAll<HTMLButtonElement>(`${within} button`)].find(
      (element) => (element.title || element.textContent?.trim()) === label,
    );
  const choose = async (file: File) => {
    const input = root().querySelector<HTMLInputElement>('#document-file')!;
    Object.defineProperty(input, 'files', { value: [file], configurable: true });
    input.dispatchEvent(new Event('change'));
    await settle();
  };

  it('joint un PDF à la version relue, puis demande de recharger', async () => {
    await reply('GET', []);
    expect(root().textContent).toContain('Aucun PDF joint.');
    const file = new File(['%PDF-'], 'avis.pdf');
    await choose(file);
    button('Joindre')!.click();
    const { body } = await reply('POST', original, 201);
    const form = body as FormData;
    expect([form.get('kind'), form.get('version')]).toEqual(['AVIS_ORIGINAL', '3']);
    expect((form.get('file') as File).name).toBe('avis.pdf');
    expect(changes).toBe(1);

    // La nouvelle version de l'avis fait relire la liste.
    fixture.componentRef.setInput('notice', { ...notice, version: 4 });
    await reply('GET', [original]);
    expect(root().querySelector('.name strong')?.textContent).toBe('<b>avis</b>.pdf');
    expect(root().textContent).toContain('240 Ko');
    expect(root().querySelector<HTMLSelectElement>('select')!.value).toBe('PIECE_JOINTE');
  });

  it("refuse avant l'envoi un fichier trop lourd ou d'un autre format", async () => {
    await reply('GET', []);
    await choose(new File(['x'], 'avis.docx'));
    expect(root().querySelector('.field-error')?.textContent).toBe('Choisissez un fichier PDF.');
    const heavy = new File(['x'], 'avis.pdf');
    Object.defineProperty(heavy, 'size', { value: 12 * 1024 * 1024 });
    await choose(heavy);
    expect(root().querySelector('.field-error')?.textContent).toContain('12,0 Mo');
    expect(button('Joindre')!.disabled).toBe(true);
  });

  it("explique le refus de l'API et garde le fichier choisi", async () => {
    await reply('GET', []);
    await choose(new File(['x'], 'avis.pdf'));
    button('Joindre')!.click();
    const errors = [{ field: 'file', message: "Ce fichier n'est pas un PDF." }];
    await reply('POST', { code: 'VALIDATION_FAILED', detail: 'Invalide.', errors }, 400);
    expect(root().querySelector('.alert')?.textContent).toContain("Ce fichier n'est pas un PDF.");
    expect(button('Joindre')!.disabled).toBe(false);
    expect(changes).toBe(0);
  });

  it('retire un PDF après confirmation', async () => {
    await reply('GET', [original]);
    button('Retirer')!.click();
    await settle();
    backend.expectNone((request) => request.method === 'DELETE');
    button('Retirer', 'dialog')!.click();
    const request = await reply('DELETE', null, 204, `${URL}/d1`);
    expect(request.params.get('version')).toBe('3');
    expect(root().querySelector('dialog')).toBeNull();
    expect(changes).toBe(1);
  });

  it("ne propose que la lecture quand l'avis n'est plus modifiable", async () => {
    fixture.componentRef.setInput('editable', false);
    await reply('GET', [original]);
    expect(button('Télécharger')).toBeDefined();
    expect(button('Retirer')).toBeUndefined();
    expect(root().querySelector('form')).toBeNull();
  });

  it('affiche des tailles lisibles', () => {
    expect([10, 245_760, 1_572_864].map(formatSize)).toEqual(['1 Ko', '240 Ko', '1,5 Mo']);
  });
});
