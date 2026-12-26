import { Directive, ElementRef, effect, inject, input } from '@angular/core';
import type { PageViewport, PDFPageProxy, TextLayer } from 'pdfjs-dist';

@Directive({ selector: '[pdfTextPage]' })
export class PdfTextLayerDirective {
  readonly pdfTextPage = input.required<PDFPageProxy>();
  readonly viewport = input.required<PageViewport>();
  private readonly element = inject(ElementRef<HTMLDivElement>).nativeElement;

  constructor() {
    effect(onCleanup => {
      const page = this.pdfTextPage();
      const viewport = this.viewport();
      const surface = this.element.parentElement!;
      const resize = () => {
        // The canvas can shrink to fit its column independently of the PDF zoom.
        const scale = viewport.scale * viewport.userUnit * surface.getBoundingClientRect().width / viewport.width;
        this.element.style.setProperty('--total-scale-factor', String(scale));
      };
      resize();
      const observer = new ResizeObserver(resize);
      observer.observe(surface);
      let layer: TextLayer | undefined;
      let disposed = false;
      onCleanup(() => {
        disposed = true;
        observer.disconnect();
        layer?.cancel();
        this.element.replaceChildren();
      });
      void import('pdfjs-dist/legacy/build/pdf.mjs').then(async pdfjs => {
        if (disposed) return;
        layer = new pdfjs.TextLayer({ container: this.element, viewport, textContentSource: page.streamTextContent() });
        await layer.render();
      }).catch(error => {
        if (!disposed) console.warn('Textebene konnte nicht geladen werden:', error);
      });
    });
  }
}
