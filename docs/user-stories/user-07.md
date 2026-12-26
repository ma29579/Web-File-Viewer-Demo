**Als Anwender:in** möchte ich auf einer PDF-Seite Sticker platzieren und mit Pfeilen auf einzelne Stellen zeigen, damit ich Inhalte für andere hervorheben kann, ohne das Originaldokument zu verändern.

**Akzeptanzkriterien:**
- Ich kann einen Sticker als Stempel platzieren und einen Pfeil durch Wahl von Startpunkt und Pfeilspitze zeichnen.
- Das Backend speichert die Annotationen als eigenständiges XFDF-Dokument im Object Storage, eindeutig zugeordnet zur `mediaId` des PDFs. Die gespeicherte PDF-Datei und die über ihren Streaming-Endpunkt ausgelieferten Bytes sind vor und nach dem Speichern identisch.
- Beim erneuten Öffnen lädt der Viewer das zugehörige XFDF-Dokument separat und legt die Markierungen über die jeweilige PDF-Seite. Beim Zoomen bleiben Sticker und Pfeilspitze an derselben Text- oder Bildstelle. In der Vergleichsansicht erscheinen sie nur auf dem zugehörigen Dokument.
- Ein PDF ohne XFDF-Dokument lässt sich wie bisher öffnen und erhält sein Annotationsdokument beim ersten Speichern.

**Format:** [XFDF 3.0 (ISO 19444-1:2019)](https://www.iso.org/standard/74272.html). Sticker werden als Stempelannotation (`stamp`), Pfeile als Linienannotation (`line`) mit Pfeilspitze am Endpunkt dargestellt. Positionen beziehen sich auf die PDF-Seite, nicht auf Bildschirmpixel.
