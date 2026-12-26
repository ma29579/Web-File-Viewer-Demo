# Web-File-Viewer

In diesem Repository wird ein System zur Betrachtung von verschiedenen Dokumenten im Web-Browser entwickelt.

Hierdurch sollen Dokumente (PDF-Format) und Videos (MP4) für Anwender:innen möglichst effizient und intuitiv angezeigt werden.

## Aufruf aus einer Fachanwendung

Die Fachanwendung bestimmt die Auswahl über die Viewer-URL: `/?mediaId=<UUID>&mediaId=<UUID>`. Jeder Parameter bezeichnet ein PDF oder MP4 anhand seiner Backend-ID. Der Viewer lädt ausschließlich Metadaten dieser IDs und öffnet das erste abrufbare Medium. Navigation, Suche, Vergleichsansicht und Kommentare beziehen sich auf diese Auswahl. Ohne Auswahl wird kein Gesamtkatalog geladen. Ein neuer Link ersetzt den bisherigen Arbeitsbereich, auch bei Navigation im selben Tab.

Die Kommentaransicht ist beim Öffnen sichtbar. Nutzer:innen können sie während der Anzeige über die Kopfzeile aus- und wieder einblenden. Der Medienbereich erhält die frei werdende Breite; die Sichtbarkeit ist unabhängig von der Aufruf-URL.

## Tech-Stack

### Frontend

Das Frontend wird in Angular entwickelt.
Hier wird Angular 21 als aktuelle LTS-Version genutzt.

### Backend

Für den Abruf der Dokumente aus der Infrastruktur-Komponente wird eine Java-Anwendung auf Basis von Spring Boot verwendet.
Für die Anwendung wird auf Java 25 als aktuelle LTS-Version zurückgegriffen.

### Infrastruktur

Die anzuzeigenden Dateien (z.B. Videos und Dokumente) werden in einem Object-Storage-System abgelegt und verwaltet.

Als Datenbank wird postgres genutzt.

### Sonstiges

Die Anwendungen werden in einem Git-Mono-Repository verwaltet.

Für die lokale Entwicklung startet Docker Compose ausschließlich PostgreSQL und den S3-kompatiblen Object Storage (RustFS). Backend und Frontend laufen direkt auf dem Entwicklungsrechner mit Maven bzw. npm.

Für die URL-Auswahl nutzt das Frontend die bestehende REST-API für einzelne Medien. PDF- und MP4-Inhalte werden weiterhin über HTTP mit Byte-Range-Unterstützung gestreamt.

## Dokumentation

Architecture-Decision-Records werden in dem Unterverzeichnis _docs/adr_ abgelegt.

Weitere Anforderungen für die Anwendungen finden sich im Verzeichnis _docs/user-stories_.
