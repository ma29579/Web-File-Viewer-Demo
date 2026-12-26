**Als Entwickler:in einer Fachanwendung** möchte ich Backend-IDs in einer Viewer-URL übergeben, damit ich eine Medienauswahl ohne zusätzlichen Integrationsdienst öffnen kann.

**Akzeptanzkriterien:**
- Der Aufruf akzeptiert einen wiederholbaren Query-Parameter `mediaId` mit je einer UUID für PDF oder MP4. Doppelte IDs werden nur einmal aufgelöst.
- Der Viewer ruft Metadaten per `GET /api/v1/media/{id}` ab. Er lädt zu keinem Zeitpunkt ersatzweise die gesamte Medienliste.
- Ungültige oder nicht abrufbare IDs erzeugen einen Hinweis; gültige Treffer desselben Links bleiben nutzbar. Verspätete Antworten eines früheren Aufrufs dürfen die neue Auswahl nicht überschreiben.
