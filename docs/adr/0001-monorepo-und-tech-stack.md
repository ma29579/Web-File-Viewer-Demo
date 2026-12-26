# ADR-0001: Monorepo-Struktur und Tech-Stack (Angular 21, Java 25, Spring Boot, PostgreSQL, S3 Object Storage)

- **Status:** Akzeptiert
- **Datum:** 2026-12-26

## Kontext

Es soll ein Web-File-Viewer zur schnellen und intuitiven Anzeige von PDF-Dokumenten und MP4-Videos inklusive Kommentierungs- und Protokollierungsfunktionen entwickelt werden. Gemäß `AGENTS.md` sind folgende Rahmenbedingungen vorgegeben:

- Verwaltung aller Systembestandteile in einem gemeinsamen Git-Mono-Repository
- Frontend auf Basis von Angular 21 (aktuelle LTS-Version)
- Backend auf Basis von Java 25 (aktuelle LTS-Version) und Spring Boot
- Persistenz strukturierter Metadaten und Kommentare in PostgreSQL
- Ablage binärer Mediendateien in einem Object-Storage-System
- Ausschließliche Kommunikation zwischen Frontend und Backend über REST-APIs
- Lokale Bereitstellung der Infrastruktur über Docker Compose

## Entscheidung

1. **Repository-Layout:**
   - `/backend`: Spring-Boot-Anwendung (Maven, Java 25)
   - `/frontend`: Angular-21-Single-Page-Application (Standalone Components, Signals)
   - `/docs/adr` & `/docs/user-stories`: Architekturentscheidungen und fachliche Anforderungen
   - `/docker-compose.yml`: Lokale Entwicklungsinfrastruktur mit PostgreSQL 17 und RustFS (S3-kompatibler Object Storage). Backend und Frontend starten lokal mit Maven bzw. npm.
2. **Ausschließliche REST-Kommunikation:**
   - Das Frontend greift niemals direkt auf den Object Storage (z. B. über S3 Presigned URLs) zu, sondern konsumiert sämtliche Metadaten, Streams und Kommentare ausschließlich über versionierte REST-Endpunkte (`/api/v1/...`) des Backends.
3. **OpenAPI-First-Dokumentation (`dev-01`):**
   - Mittels `springdoc-openapi` wird aus Annotationen automatisch eine vollständige OpenAPI-3.1-Spezifikation (`/v3/api-docs`) samt Swagger UI (`/swagger-ui.html`) erzeugt.

## Konsequenzen

- **Positiv:** Klare Trennung von Verantwortlichkeiten, einheitliche Sicherheits- und CORS-Grenze am Backend, konsistente Versionierung von API-Verträgen im selben Repository.
- **Negativ / Trade-off:** Da Binärdaten durch das Backend geleitet werden, muss das Backend zwingend speicherschonendes Streaming ohne Pufferung im JVM-Heap einsetzen (siehe ADR-0002).
