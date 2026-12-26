# Web-File-Viewer

Ein performantes Web-System zur schnellen und intuitiven Betrachtung von **PDF-Dokumenten** und **MP4-Videos** inklusive kollaborativer Kommentarfunktion und revisionssicherem Änderungsprotokoll.

## Überblick & Funktionsumfang

**Aufruf aus der Fachanwendung:** Die Viewer-URL enthält pro gewünschtem PDF oder MP4 einen Query-Parameter `mediaId` mit der UUID aus dem Backend (z. B. aus der Upload-Antwort). Beispiel mit zwei Platzhalter-UUIDs:

```text
http://localhost:4200/?mediaId=11111111-1111-4111-8111-111111111111&mediaId=22222222-2222-4222-8222-222222222222
```

Ohne `mediaId` bleibt der Viewer leer. Bei mehreren IDs öffnet er das erste abrufbare Medium; die übrigen stehen in der Navigation zur Auswahl. Die URL beschränkt die Anzeige, sie erteilt keine Zugriffsrechte.

- **Schnellanzeige unter einer Sekunde (`user-01`):**
  - PDF-Dokumente werden über HTTP-Byte-Ranges (`206 Partial Content`) gestreamt; Seite 1 wird unmittelbar gerendert, während Folgeseiten per `IntersectionObserver` beim Scrollen nachgeladen werden.
  - MP4-Videos (`faststart`-optimiert) starten über das native HTML5-Video-Streaming ohne Vorab-Download der Gesamtdatei.
- **Speicherschonendes Backend-Streaming (`dev-02`, `dev-03`):**
  - Direkter Stream-Durchgriff auf den S3-kompatiblen Object Storage (`S3Client#getObject` → `ResponseInputStream` → `StreamingResponseBody` mit konstantem 64-KB-Puffer) ohne Pufferung kompletter Dateien im JVM-Heap.
- **Mehrstufiges Frontend-Lazy-Loading (`dev-04`):**
  - Angular-Route-Splitting (`loadComponent`), `@defer`-Blöcke für Viewer- und Kommentar-Komponenten, dynamischer Web-Worker-Import von `pdfjs-dist` sowie seitenweises PDF-Lazy-Loading.
- **Multi-Dokument-Ansicht & exklusiver Video-Modus (`user-03`, `user-04`):**
  - Beliebig viele PDF-Dokumente können gleichzeitig nebeneinander (Split-/Grid-Ansicht) in einem Browser-Tab verglichen und über den Navigationsbereich gewechselt werden.
  - Jedes Objekt trägt den vom Backend vorgegebenen Titel (`title`).
  - Videos werden strikt einzeln angezeigt (kein gleichzeitiges Anzeigen mehrerer Videos oder Mischbetrieb mit Dokumenten).
- **Kollaborative Kommentare & lückenloses Änderungsprotokoll (`user-02`):**
  - Erstellen, Einsehen, Bearbeiten und Löschen von Kommentaren durch verschiedene Nutzer:innen (inklusive optionaler PDF-Seiten- oder Video-Zeitstempel-Verknüpfung).
  - Unveränderliches Audit-Log (`CREATED`, `UPDATED`, `DELETED`) in PostgreSQL mit Vorher-/Nachher-Vergleich – auch für gelöschte Kommentare.
- **Vollständige OpenAPI-Dokumentation (`dev-01`):**
  - Aussagekräftige Beschreibung aller REST-Endpunkte, Parameter, Antwortcodes und Schemata unter `/swagger-ui.html` und `/v3/api-docs`.

**Kommentaransicht:** Über „Kommentare ausblenden“ in der Kopfzeile erhält die geöffnete PDF- oder Videoansicht mehr Platz. „Kommentare einblenden“ stellt die Seitenleiste wieder her, ohne das Medium neu zu öffnen.

## Tech-Stack

| Bereich | Technologie |
|---|---|
| **Frontend** | Angular 21 (LTS), TypeScript, Standalone Components, Signals, `@defer`, `pdfjs-dist` |
| **Backend** | Java 25 (LTS), Spring Boot 4.2, Spring Data JPA, Flyway, AWS SDK for Java v2 (S3), `springdoc-openapi` |
| **Datenbank** | PostgreSQL 17 |
| **Object Storage** | RustFS (S3-kompatibler Object Storage) |
| **Lokale Infrastruktur** | Docker & Docker Compose |

## Projektstruktur (Monorepo)

```text
.
├── AGENTS.md                   # Projektrahmen & Architekturvorgaben
├── docker-compose.yml          # PostgreSQL 17 und RustFS für die lokale Entwicklung
├── docs/
│   ├── adr/                    # Architecture Decision Records (ADR-0001 bis ADR-0005)
│   └── user-stories/           # Fachliche und technische User-Stories
├── backend/                    # Spring-Boot-Anwendung (Java 25, Maven)
└── frontend/                   # Angular-21-Anwendung
```

## Lokale Entwicklung starten

Docker Compose startet nur die Infrastruktur. Backend und Frontend laufen mit JDK 25 und Maven bzw. Node.js 24 und npm lokal in separaten Terminals.

### 1. Infrastruktur starten (PostgreSQL & Object Storage)

```bash
docker compose up -d
```

- **PostgreSQL:** `localhost:5432` (Datenbank/Benutzer/Passwort: `fileviewer`)
- **Object Storage S3-API (RustFS):** `http://localhost:9000` (Konsole: `http://localhost:9001`, Login: `minioadmin` / `minioadmin`)

### 2. Backend starten (Java 25)

Bei jedem Backend-Start prüft der `DemoDataInitializer` die vier Testmedien aus [`testdata/files/`](testdata/files/). Er ergänzt fehlende Objekte und Metadaten auch in einer bereits befüllten Umgebung. Die IDs bleiben über Neustarts und neu angelegte Volumes hinweg stabil. Einen Beispielkommentar erzeugt der Import nur beim erstmaligen Anlegen des jeweiligen Datenbanksatzes.

| Testmedium | Direkt im lokalen Viewer öffnen |
|---|---|
| Flusspferd – Wikipedia (PDF) | [Dokument öffnen](http://localhost:4200/?mediaId=1fff3f18-bec2-47f9-94d3-4e2f15025b89) |
| Nürnberg – Wikipedia (PDF) | [Dokument öffnen](http://localhost:4200/?mediaId=e4665303-fc51-4719-a180-ef9460c80e76) |
| Nilpferde im Wasser (animiertes MP4, 6 s) | [Video öffnen](http://localhost:4200/?mediaId=24f57ac4-79a6-4039-a119-d5167d91d3d8) |
| Giraffen in der Savanne (animiertes MP4, 6 s) | [Video öffnen](http://localhost:4200/?mediaId=bb590e6b-ad90-4296-8870-e0d64b98dd73) |

**[Alle vier Testmedien im Viewer öffnen](http://localhost:4200/?mediaId=1fff3f18-bec2-47f9-94d3-4e2f15025b89&mediaId=e4665303-fc51-4719-a180-ef9460c80e76&mediaId=24f57ac4-79a6-4039-a119-d5167d91d3d8&mediaId=bb590e6b-ad90-4296-8870-e0d64b98dd73)**

Alle vier Dateien heißen `<mediaId>.pdf` bzw. `<mediaId>.mp4`. Im Aufruflink wird nur die UUID übergeben, ohne Dateiendung.

Der Standardpfad `../testdata/files` gilt beim Start aus `backend/`. Bei anderem Arbeitsverzeichnis den absoluten Pfad mit `APP_TESTDATA_DIRECTORY` setzen. Außerhalb der lokalen Entwicklung lässt sich der Import mit `--app.seed-demo-data=false` deaktivieren.

```bash
cd backend
mvn spring-boot:run
```

> **Hinweis (Betrieb ohne laufenden Docker-Daemon):** Für schnelle lokale Tests ohne Container steht zusätzlich das Profil `local` bereit (`mvn spring-boot:run -Dspring-boot.run.profiles=local`), das Dateisystem-Streaming und eine lokale Datenbank im PostgreSQL-Kompatibilitätsmodus nutzt.

- **REST-API Basis-URL:** `http://localhost:8080/api/v1`
- **Swagger UI (OpenAPI):** `http://localhost:8080/swagger-ui.html`
- **OpenAPI JSON:** `http://localhost:8080/v3/api-docs`

### 3. Frontend starten (Angular 21)

```bash
cd frontend
npm ci
npm start
```

Die Anwendung ist anschließend unter **`http://localhost:4200`** erreichbar (REST-Aufrufe unter `/api` werden über `proxy.conf.json` automatisch an `http://localhost:8080` weitergeleitet).

## Tests & Build ausführen

### Manueller Test: Eines von zwei Medien fehlt

**Voraussetzung:** Der lokale Viewer läuft mit den Testdaten. Die UUID `11111111-1111-4111-8111-111111111111` ist syntaktisch gültig, gehört aber zu keinem Medium im Testbestand.

**Durchführung:** [Viewer mit der unbekannten UUID und dem Flusspferd-PDF öffnen](http://localhost:4200/?mediaId=11111111-1111-4111-8111-111111111111&mediaId=1fff3f18-bec2-47f9-94d3-4e2f15025b89). Die unbekannte ID steht absichtlich zuerst.

**Erwartetes Ergebnis:**
- Die Metadatenanfrage für die erste ID liefert `404 Not Found`, die für das Flusspferd-PDF `200 OK`.
- „Flusspferd – Wikipedia“ öffnet sich automatisch und ist der einzige Eintrag in der Mediennavigation.
- Der Viewer zeigt den Hinweis „Eine oder mehrere Medien-IDs sind ungültig oder nicht abrufbar.“

### Backend (JUnit 5 & MockMvc Integrationstests)

```bash
cd backend
mvn test
```

### Frontend (Vitest Unit-Tests & Production-Build)

```bash
cd frontend
npx ng test --watch=false
npm run build
```

## Architekturdiagramm: Vom Aufruflink zur Medienanzeige

```mermaid
sequenceDiagram
    participant App as Drittanwendung
    participant UI as Angular-Viewer im Browser
    participant API as Spring-Boot-Backend
    participant DB as PostgreSQL
    participant S3 as RustFS (S3)

    App->>App: Viewer-URL mit einem mediaId-Parameter je Medium erstellen
    App->>UI: URL im Browser öffnen
    UI->>UI: UUIDs prüfen und Duplikate entfernen

    Note over UI,API: Je gültiger UUID eine parallele Metadatenanfrage
    UI->>API: GET /api/v1/media/{id}
    API->>DB: Metadaten zur UUID lesen
    DB-->>API: Datensatz oder kein Treffer
    alt Medium vorhanden
        API-->>UI: 200 JSON mit Titel, Medientyp und streamUrl
    else UUID unbekannt
        API-->>UI: 404 Not Found
    end

    UI->>UI: Navigation aus Treffern aufbauen
    opt Mindestens ein Medium ist abrufbar
        UI->>API: GET /api/v1/media/{id}/stream, optional mit Range-Header
        API->>DB: Objektschlüssel und Dateigröße zur UUID lesen
        DB-->>API: Objektschlüssel und Dateigröße
        API->>S3: GetObject für die Datei oder den angeforderten Bytebereich
        S3-->>API: Bytestrom
        API-->>UI: PDF oder MP4 streamen (200 OK oder 206 Partial Content)
        UI->>UI: PDF-Seite rendern oder Video abspielen
    end
```

Der Viewer öffnet das erste abrufbare Medium in URL-Reihenfolge. Fehlt eines, erscheint ein Hinweis und die übrigen Treffer bleiben verfügbar. Ohne gültige `mediaId` erfolgt keine Medienanfrage. Beim Blättern oder Springen im Video kann der Browser weitere Bytebereiche über denselben Streaming-Endpunkt anfordern.

Auch für begleitende Daten ist das Backend der Ansprechpartner: **Kommentare und ihre Änderungshistorie** liegen in PostgreSQL. **PDF-Annotationen** lädt und speichert das Backend als separates XFDF-Dokument in RustFS; das Original-PDF bleibt unverändert.

## Architektur-Dokumentation (ADRs)

Alle Architekturentscheidungen sind unter [`docs/adr/`](docs/adr/) dokumentiert:

1. [ADR-0001: Monorepo-Struktur und Tech-Stack](docs/adr/0001-monorepo-und-tech-stack.md)
2. [ADR-0002: Speicherschonendes Streaming mit HTTP-Range-Unterstützung aus dem Object Storage](docs/adr/0002-object-storage-http-range-streaming.md)
3. [ADR-0003: Mehrstufiges Lazy-Loading und Schnellanzeige (< 1 Sekunde) im Frontend](docs/adr/0003-frontend-lazy-loading-und-schnellanzeige.md)
4. [ADR-0004: Multi-Dokument-Arbeitsbereich mit exklusivem Einzel-Video-Modus](docs/adr/0004-multi-dokument-ansicht-und-einzel-video-modus.md)
5. [ADR-0005: Kollaborative Kommentare mit unveränderlichem Änderungsprotokoll (Audit-Log)](docs/adr/0005-kommentar-versionierung-und-audit-log.md)
