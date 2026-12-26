import {
  ChangeDetectorRef,
  Component,
  computed,
  ElementRef,
  OnDestroy,
  effect,
  inject,
  input,
  output,
  signal,
  viewChild,
  viewChildren
} from '@angular/core';
import { MediaObject } from '../../core/models/media.model';
import { MediaApiService } from '../../core/services/media-api.service';
import type { PageViewport, PDFDocumentLoadingTask, PDFDocumentProxy, PDFPageProxy } from 'pdfjs-dist';
import { PdfTextLayerDirective } from './pdf-text-layer.directive';
import { PdfAnnotations } from './pdf-annotations';

interface PageSlot {
  page?: PDFPageProxy;
  viewport?: PageViewport;
  pageNumber: number;
  rendered: boolean;
  rendering: boolean;
  widthPx: number;
  heightPx: number;
}

@Component({
  selector: 'app-pdf-viewer',
  standalone: true,
  imports: [PdfTextLayerDirective],
  providers: [PdfAnnotations],
  templateUrl: './pdf-viewer.component.html',
  styleUrl: './pdf-viewer.component.scss'
})
export class PdfViewerComponent implements OnDestroy {
  private readonly mediaApi = inject(MediaApiService);
  private readonly cdr = inject(ChangeDetectorRef);
  readonly annotations = inject(PdfAnnotations);
  readonly marksByPage = computed(() => {
    const marks = this.annotations.marks();
    const draft = this.annotations.draft();
    const pages = new Map<number, typeof marks>();
    for (const mark of draft ? [...marks, draft] : marks) {
      const page = pages.get(mark.page);
      if (page) page.push(mark);
      else pages.set(mark.page, [mark]);
    }
    return pages;
  });

  readonly media = input.required<MediaObject>();
  private readonly streamUrl = computed(() => this.mediaApi.resolveStreamUrl(this.media()));
  readonly isFocused = input<boolean>(false);
  readonly showCloseButton = input<boolean>(true);

  readonly focusRequested = output<void>();
  readonly closeRequested = output<void>();
  readonly currentPageChange = output<number>();

  readonly scrollContainer = viewChild<ElementRef<HTMLDivElement>>('scrollContainer');
  private readonly pageFrames = viewChildren<ElementRef<HTMLDivElement>>('pageFrame');
  private navigationScrollTop: number | null = null;

  readonly loading = signal<boolean>(true);
  readonly errorMessage = signal<string | null>(null);
  readonly totalPages = signal<number>(0);
  readonly currentPage = signal<number>(1);
  readonly zoomScale = signal<number>(1.15);
  readonly firstPageLatencyMs = signal<number | null>(null);
  readonly pages = signal<PageSlot[]>([]);
  readonly renderedPageCount = signal<number>(0);

  private pdfDoc: PDFDocumentProxy | null = null;
  private loadingTask: PDFDocumentLoadingTask | null = null;
  private intersectionObserver: IntersectionObserver | null = null;
  private loadSequence = 0;

  constructor() {
    effect(() => {
      void this.loadPdfStream(this.streamUrl());
    });
  }

  ngOnDestroy(): void {
    ++this.loadSequence;
    this.cleanupPdfResources();
  }

  ngOnInit(): void {
    this.annotations.load(this.media().id);
  }

  zoomIn(): void {
    const next = Math.min(2.2, Number((this.zoomScale() + 0.2).toFixed(2)));
    this.applyZoom(next);
  }

  zoomOut(): void {
    const next = Math.max(0.65, Number((this.zoomScale() - 0.2).toFixed(2)));
    this.applyZoom(next);
  }

  resetZoom(): void {
    this.applyZoom(1.15);
  }

  scrollToPage(pageNumber: number): void {
    const container = this.scrollContainer()?.nativeElement;
    const target = this.pageFrames()[pageNumber - 1]?.nativeElement;
    if (!container || !target) return;

    this.focusRequested.emit();
    container.scrollTo({ top: target.offsetTop, behavior: 'instant' });
    // Near the end several short pages can share the same clamped scroll position.
    this.navigationScrollTop = container.scrollTop;
    this.setCurrentPage(pageNumber);
  }

  onScroll(): void {
    const container = this.scrollContainer()?.nativeElement;
    const frames = this.pageFrames();
    if (!container || !frames.length || container.scrollTop === this.navigationScrollTop) return;
    this.navigationScrollTop = null;

    // For manual scrolling, use a reading line in the upper third of the viewport.
    if (container.scrollTop <= 0) return this.setCurrentPage(1);
    if (container.scrollTop + container.clientHeight >= container.scrollHeight - 1) {
      return this.setCurrentPage(frames.length);
    }
    const readingLine = container.scrollTop + container.clientHeight * 0.35;
    let first = 0;
    let last = frames.length - 1;
    while (first < last) {
      const middle = Math.ceil((first + last) / 2);
      if (frames[middle].nativeElement.offsetTop <= readingLine) first = middle;
      else last = middle - 1;
    }
    this.setCurrentPage(first + 1);
  }

  private setCurrentPage(page: number): void {
    if (page === this.currentPage()) return;
    this.currentPage.set(page);
    this.currentPageChange.emit(page);
  }

  private applyZoom(newScale: number): void {
    if (newScale === this.zoomScale()) {
      return;
    }
    this.zoomScale.set(newScale);
    if (this.pdfDoc) {
      void this.reinitializeSlotsForScale(this.loadSequence);
    }
  }

  private async loadPdfStream(streamUrl: string): Promise<void> {
    const seq = ++this.loadSequence;
    this.cleanupPdfResources();

    this.loading.set(true);
    this.errorMessage.set(null);
    this.firstPageLatencyMs.set(null);
    this.pages.set([]);
    this.renderedPageCount.set(0);
    this.currentPage.set(1);
    this.navigationScrollTop = null;

    const startTime = performance.now();

    try {
      // Dynamisches Lazy-Loading der browserkompatiblen PDF.js-Engine inkl. Polyfills (dev-04)
      const pdfjs = await import('pdfjs-dist/legacy/build/pdf.mjs');
      if (pdfjs.GlobalWorkerOptions.workerSrc !== '/assets/pdf.worker.min.mjs') {
        pdfjs.GlobalWorkerOptions.workerSrc = '/assets/pdf.worker.min.mjs';
      }

      if (seq !== this.loadSequence) {
        return;
      }

      // HTTP-Range-Streaming aktivieren: disableAutoFetch verhindert den Komplett-Download,
      // sodass Seite 1 unmittelbar per Range-Request geladen und angezeigt wird (dev-02, dev-04, user-01).
      const task = pdfjs.getDocument({
        url: streamUrl,
        rangeChunkSize: 65_536,
        disableAutoFetch: true,
        disableStream: true,
        standardFontDataUrl: '/assets/standard_fonts/',
        cMapUrl: '/assets/cmaps/',
        cMapPacked: true
      });
      this.loadingTask = task;

      const doc = await task.promise;
      if (seq !== this.loadSequence) {
        return;
      }

      this.pdfDoc = doc;
      this.totalPages.set(doc.numPages);

      await this.reinitializeSlotsForScale(seq, startTime);
    } catch (err) {
      if (seq === this.loadSequence) {
        console.error('Fehler beim PDF-Streaming:', err);
        this.loading.set(false);
        this.errorMessage.set(
          err instanceof Error
            ? `Dokument konnte nicht gestreamt werden: ${err.message}`
            : 'Dokument konnte nicht geladen werden.'
        );
      }
    }
  }

  private async reinitializeSlotsForScale(seq: number, measureStart?: number): Promise<void> {
    const doc = this.pdfDoc;
    if (!doc) {
      return;
    }

    this.intersectionObserver?.disconnect();

    const firstPage = await doc.getPage(1);
    if (seq !== this.loadSequence) {
      return;
    }

    const baseViewport = firstPage.getViewport({ scale: this.zoomScale() });
    const slots: PageSlot[] = Array.from({ length: doc.numPages }, (_, idx) => ({
      pageNumber: idx + 1,
      rendered: false,
      rendering: false,
      widthPx: Math.round(baseViewport.width),
      heightPx: Math.round(baseViewport.height)
    }));

    this.pages.set(slots);
    this.renderedPageCount.set(0);
    this.loading.set(false);

    // Synchrones DOM-Update erzwingen (wichtig für Zoneless Angular 21), damit <canvas>-Elemente sofort existieren
    this.cdr.detectChanges();

    if (seq !== this.loadSequence) {
      return;
    }

    await this.renderSinglePage(1, seq);
    if (seq !== this.loadSequence || !this.pages()[0]?.rendered) return;
    if (measureStart !== undefined) {
      this.firstPageLatencyMs.set(Math.max(1, Math.round(performance.now() - measureStart)));
      this.currentPageChange.emit(this.currentPage());
    }
    this.setupLazyPageObserver(seq);
  }

  private setupLazyPageObserver(seq: number): void {
    const container = this.scrollContainer()?.nativeElement;
    if (!container || typeof IntersectionObserver === 'undefined') {
      return;
    }

    this.intersectionObserver?.disconnect();
    this.intersectionObserver = new IntersectionObserver(
      (entries) => {
        for (const entry of entries) {
          if (entry.isIntersecting) {
            const pageNo = Number((entry.target as HTMLElement).dataset['page']);
            if (pageNo >= 1) {
              void this.renderSinglePage(pageNo, seq);
            }
          }
        }
      },
      {
        root: container,
        rootMargin: '280px 0px'
      }
    );

    const targets = container.querySelectorAll<HTMLElement>('[data-page]');
    targets.forEach((el) => this.intersectionObserver?.observe(el));
  }

  private async renderSinglePage(pageNumber: number, seq: number): Promise<void> {
    const doc = this.pdfDoc;
    if (!doc || seq !== this.loadSequence) {
      return;
    }

    const currentSlot = this.pages().find((p) => p.pageNumber === pageNumber);
    if (!currentSlot || currentSlot.rendered || currentSlot.rendering) {
      return;
    }

    this.updateSlot(pageNumber, { rendering: true });

    try {
      const page = await doc.getPage(pageNumber);
      if (seq !== this.loadSequence) {
        return;
      }

      const dpr = Math.min(window.devicePixelRatio || 1, 2);
      const cssViewport = page.getViewport({ scale: this.zoomScale() });
      const renderViewport = page.getViewport({ scale: this.zoomScale() * dpr });

      const container = this.scrollContainer()?.nativeElement;
      const canvas = container?.querySelector<HTMLCanvasElement>(
        `canvas[data-canvas-page="${pageNumber}"]`
      );
      if (!canvas) {
        throw new Error('Die Zeichenfläche fehlt.');
      }

      canvas.width = Math.floor(renderViewport.width);
      canvas.height = Math.floor(renderViewport.height);
      canvas.style.width = `${Math.round(cssViewport.width)}px`;

      await page.render({
        canvas,
        viewport: renderViewport
      }).promise;

      if (seq === this.loadSequence) {
        this.updateSlot(pageNumber, {
          page,
          viewport: cssViewport,
          rendered: true,
          rendering: false,
          widthPx: Math.round(cssViewport.width),
          heightPx: Math.round(cssViewport.height)
        });
        this.renderedPageCount.set(this.pages().filter((p) => p.rendered).length);
      }
    } catch (err) {
      console.error(`Fehler beim Rendern von Seite ${pageNumber}:`, err);
      if (seq === this.loadSequence) {
        this.updateSlot(pageNumber, { rendering: false });
        this.errorMessage.set(`Seite ${pageNumber} konnte nicht angezeigt werden: ${err instanceof Error ? err.message : err}`);
      }
    }
  }

  private updateSlot(pageNumber: number, patch: Partial<PageSlot>): void {
    this.pages.update((list) =>
      list.map((slot) => (slot.pageNumber === pageNumber ? { ...slot, ...patch } : slot))
    );
  }

  private cleanupPdfResources(): void {
    this.intersectionObserver?.disconnect();
    this.intersectionObserver = null;
    this.pdfDoc = null;
    if (this.loadingTask) {
      void this.loadingTask.destroy();
      this.loadingTask = null;
    }
  }
}
