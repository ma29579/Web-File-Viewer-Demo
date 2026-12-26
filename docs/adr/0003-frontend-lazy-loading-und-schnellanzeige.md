# ADR-0003: Mehrstufiges Lazy-Loading und Schnellanzeige (< 1 Sekunde) im Frontend

- **Status:** Akzeptiert
- **Datum:** 2026-12-26
- **Bezug:** `dev-04`, `user-01`

## Kontext

Um die Zeit bis zur ersten Anzeige (`Time-to-First-Page` bzw. `Time-to-First-Frame`) unter einer Sekunde zu halten (`user-01`) und initialen Netzwerk- sowie Rendering-Aufwand zu minimieren (`dev-04`), dürfen weder unnötige JavaScript-Bundles noch komplette Dokumente oder nicht sichtbare Seiten im Voraus geladen werden.

## Entscheidung

Wir implementieren Lazy-Loading auf drei aufeinander abgestimmten Ebenen:

1. **Bundle- & Komponenten-Ebene (Angular 21):**
   - Routen nutzen `loadComponent` für Code-Splitting.
   - Schwere Viewer-Komponenten (`PdfViewerComponent`, `VideoViewerComponent`) und das Kommentar-Panel werden über Angular `@defer`-Blöcke eingebunden.
   - Die Bibliothek `pdfjs-dist` wird dynamisch per `import('pdfjs-dist')` erst bei Bedarf geladen und in einem Web Worker ausgeführt.
2. **PDF-Streaming & seitenweises Lazy-Loading (`IntersectionObserver`):**
   - Mit `disableAutoFetch: true` und `disableStream: true` kann PDF.js bei großen Dateien gezielt benötigte Byte-Bereiche in 64-KiB-Blöcken abrufen. Kleine PDFs können in einer einzigen Antwort geladen werden. Das Backend streamt in beiden Fällen aus dem Object Storage.
   - Alle Folgeseiten (2..N) erhalten maßstabsgetreue Platzhalter und werden erst dann über einen `IntersectionObserver` (`rootMargin: '300px'`) geladen und auf ein `<canvas>` gezeichnet, wenn sie in den sichtbaren Scrollbereich gelangen.
3. **Video-Sofortstart (`faststart` + Range-Streaming):**
   - MP4-Dateien mit vorangestelltem `moov`-Atom starten im nativen HTML5-`<video>`-Element über `206 Partial Content` sofort mit dem Abspielen des ersten Segments, ohne auf den Download der Gesamtdatei zu warten.

## Konsequenzen

- **Positiv:** Erste PDF-Seite und Videostart erfolgen im lokalen und typischen Unternehmensnetzwerk in wenigen hundert Millisekunden; Browser-Speicher bleibt auch bei vielseitigen PDFs gering.
- **Negativ / Trade-off:** Erfordert die Freigabe der CORS-Header `Accept-Ranges`, `Content-Range`, `Content-Length` und `ETag` über `Access-Control-Expose-Headers` am Backend.
