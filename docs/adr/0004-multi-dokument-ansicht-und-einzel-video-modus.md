# ADR-0004: Multi-Dokument-Arbeitsbereich mit exklusivem Einzel-Video-Modus

- **Status:** Akzeptiert
- **Datum:** 2026-12-26
- **Bezug:** `user-03`, `user-04`

## Kontext

Anwender:innen müssen komplexe Vorgänge nachvollziehen können, indem sie **mehrere PDF-Dokumente gleichzeitig** in einem Browser-Tab betrachten und über einen Navigationsbereich zwischen ihnen wechseln (`user-03`, `user-04`). Gleichzeitig schließen die Anforderungen explizit aus, dass mehrere Videos gleichzeitig angezeigt werden („mehrere Dokumente aber nicht Videos gleichzeitig“). Zudem muss jedes Dokument seinen vom Backend vorgegebenen Titel tragen.

## Entscheidung

1. **Zustandsmodell im `WorkspaceStateService` (Angular Signals):**
   - Der Arbeitsbereich unterscheidet strikt zwischen zwei exklusiven Darstellungsmodi:
     - **`DOCUMENTS`-Modus:** Hält eine geordnete Liste geöffneter Dokument-IDs (`openDocumentIds`) sowie eine aktive Fokus-ID (`activeDocumentId`). Dokumente können sowohl nebeneinander im responsiven Multi-Dokument-Grid (Split-/Vergleichsansicht) als auch im fokussierten Einzelwechsel betrachtet werden.
     - **`VIDEO`-Modus:** Hält genau eine `activeVideoId`. Das Öffnen eines Videos wechselt in den exklusiven Einzel-Video-Modus; ein weiteres ausgewähltes Video ersetzt das aktuelle Video, sodass niemals zwei Videos oder Video + Dokumente gleichzeitig wiedergegeben/angezeigt werden.
   - Die zuletzt geöffnete Dokumenten-Zusammenstellung bleibt im Hintergrund gemerkt, sodass Anwender:innen über den Navigationsbereich mit einem Klick wieder zu ihren geöffneten Dokumenten zurückkehren können.
2. **Zweistufiger Navigationsbereich:**
   - **Seitenleiste (links):** Nur die per `mediaId` im Aufruf angeforderten Dokumente und Videos, mit Backend-Titeln, Suchfilter und Aktion zum parallelen Öffnen weiterer angeforderter Dokumente (siehe `user-05`).
   - **Geöffnete-Dokumente-Leiste (oben):** Tab-/Chip-Navigation aller aktuell geöffneten Dokumente (mit Backend-Titel), um gezielt zwischen Dokumenten hin und her zu wechseln, sie zu fokussieren oder einzelne Panele zu schließen.

## Konsequenzen

- **Positiv:** Fachliche Invariante (beliebig viele Dokumente parallel, maximal ein Video exklusiv) ist zentral im State-Service abgesichert und durch Unit-Tests verifizierbar.
