**Als Entwickler:in einer Fachanwendung** möchte ich Medien ausschließlich über ihre UUID an den Viewer übergeben, damit der Aufruf unabhängig von Dateinamen, Titeln und Speicherpfaden ist.

**Akzeptanzkriterien:**
- Jeder `mediaId`-Parameter enthält genau eine Backend-UUID in der Bindestrichschreibweise `8-4-4-4-12` mit hexadezimalen Ziffern. Für mehrere Medien wird `mediaId` wiederholt; Groß- und Kleinschreibung der Hexziffern sind gleichwertig.
- Der Viewer akzeptiert weder Dateinamen (auch nicht `<UUID>.mp4` oder `<UUID>.pdf`) noch Pfade, URLs, Titel oder kommaseparierte Listen als Medien-ID. Für solche Werte sendet er keine Metadaten- oder Streaming-Anfrage.
- Bei gemischten Aufrufen werden gültige UUIDs weiterhin aufgelöst; für ungültige Werte erscheint ein Hinweis. Ohne gültige UUID bleibt die Medienauswahl leer, ohne auf den Gesamtkatalog zurückzufallen (siehe `dev-05`).
