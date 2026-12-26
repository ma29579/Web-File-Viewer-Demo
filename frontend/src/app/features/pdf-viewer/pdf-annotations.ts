import { AnnotationApiService } from '../../core/services/annotation-api.service';
import { WorkspaceStateService } from '../../core/services/workspace-state.service';
import { DestroyRef, Injectable, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import type { PageViewport } from 'pdfjs-dist';

type Tool = 'STAMP' | 'ARROW';
interface Point { x: number; y: number }
interface Mark {
  id: string;
  kind: Tool;
  page: number;
  start: Point;
  end: Point;
}

function parseXfdf(text: string): Mark[] {
  const xml = new DOMParser().parseFromString(text, 'application/xml');
  const annots = xml.getElementsByTagNameNS('http://ns.adobe.com/xfdf/', 'annots')[0];
  if (!annots) throw new Error('Ungültiges XFDF-Dokument.');
  return Array.from(annots.children).map(element => {
    const numbers = (name: string) => element.getAttribute(name)!.split(',').map(Number);
    const stamp = element.localName === 'stamp';
    const [x1, y1, x2, y2] = stamp ? numbers('rect') : [...numbers('start'), ...numbers('end')];
    return {
      id: element.getAttribute('name')!, page: Number(element.getAttribute('page')),
      kind: stamp ? 'STAMP' : 'ARROW', start: { x: x1, y: y1 }, end: { x: x2, y: y2 }
    };
  });
}

// Each open PDF owns its tools, unfinished mark and requests, also in split view.
@Injectable()
export class PdfAnnotations {
  private readonly api = inject(AnnotationApiService);
  private readonly workspace = inject(WorkspaceStateService);
  private readonly destroy = inject(DestroyRef);
  private mediaId = '';
  readonly marks = signal<Mark[]>([]);
  readonly draft = signal<Mark | null>(null);
  readonly tool = signal<Tool | null>(null);
  readonly arrowStart = signal<{page: number; point: Point} | null>(null);
  readonly ready = signal(false);
  readonly saving = signal(false);
  readonly message = signal('');

  load(mediaId: string): void {
    this.mediaId = mediaId;
    this.message.set('');
    this.api.load(mediaId).pipe(takeUntilDestroyed(this.destroy)).subscribe({
      next: xml => {
        try {
          this.marks.set(parseXfdf(xml));
          this.ready.set(true);
        } catch {
          this.message.set('Das Annotationsdokument ist nicht lesbar.');
        }
      },
      error: () => this.message.set('Annotationen konnten nicht geladen werden.')
    });
  }

  select(tool: Tool | null): void {
    this.tool.set(tool);
    this.arrowStart.set(null);
    this.draft.set(null);
    this.message.set(tool === 'STAMP' ? 'Position für den Sticker anklicken.' : tool === 'ARROW' ? 'Startpunkt des Pfeils anklicken.' : '');
  }

  place(event: MouseEvent, page: number, viewport: PageViewport): void {
    const kind = this.tool();
    if (!kind || this.saving()) return;
    const bounds = (event.currentTarget as SVGSVGElement).getBoundingClientRect();
    const [x, y] = viewport.convertToPdfPoint(
      (event.clientX - bounds.left) * viewport.width / bounds.width,
      (event.clientY - bounds.top) * viewport.height / bounds.height
    );
    let start = { x: x - 36, y: y - 12 };
    let end = { x: x + 36, y: y + 12 };
    if (kind === 'ARROW') {
      const anchor = this.arrowStart();
      if (!anchor || anchor.page !== page) {
        this.arrowStart.set({ page, point: { x, y } });
        this.message.set('Pfeilspitze auf derselben Seite anklicken.');
        return;
      }
      start = anchor.point;
      end = { x, y };
      if (start.x === x && start.y === y) return;
    }
    this.arrowStart.set(null);
    this.tool.set(null);
    this.draft.set({ id: crypto.randomUUID(), kind, page, start, end });
    this.message.set('Vorschau – noch nicht gespeichert.');
  }

  save(): void {
    const mark = this.draft();
    if (!mark || this.saving()) return;
    this.saving.set(true);
    const { id, ...payload } = mark;
    this.api.save(this.mediaId, id, { ...payload, actor: this.workspace.currentUser() }).pipe(takeUntilDestroyed(this.destroy)).subscribe({
      next: xml => {
        this.saving.set(false);
        try {
          this.marks.set(parseXfdf(xml));
          this.draft.set(null);
          this.message.set('Annotation gespeichert.');
        } catch {
          this.message.set('Speicherung konnte nicht bestätigt werden. Bitte erneut speichern.');
        }
      },
      error: () => {
        this.saving.set(false);
        this.message.set('Speichern fehlgeschlagen. Bitte erneut versuchen.');
      }
    });
  }
}
