# ADR-0002: Speicherschonendes Streaming mit HTTP-Range-Unterstützung aus dem Object Storage

- **Status:** Akzeptiert
- **Datum:** 2026-12-26
- **Bezug:** `dev-02`, `dev-03`, `user-01`

## Kontext

Große PDF-Dokumente und hochauflösende MP4-Videos können mehrere hundert Megabyte bis mehrere Gigabyte umfassen. Würde das Spring-Boot-Backend Dateien vollständig als `byte[]` in den Arbeitsspeicher laden, führte dies bereits bei wenigen parallelen Nutzer:innen zu hohem Heap-Verbrauch und potenziellen `OutOfMemoryError`-Ausnahmen. Gleichzeitig fordern Anwender:innen (`user-01`), dass sowohl die erste Seite eines PDFs als auch die Wiedergabe eines Videos in **unter einer Sekunde** startet.

## Entscheidung

1. **S3-Streaming über `ObjectStoragePort`:**
   - Der Zugriff auf den S3-kompatiblen Object Storage (MinIO / AWS S3) erfolgt über das AWS SDK for Java v2 (`S3Client#getObject`).
   - Der zurückgelieferte `ResponseInputStream<GetObjectResponse>` wird niemals komplett in den Speicher gelesen, sondern über Springs `StreamingResponseBody` in kleinen Puffern von **64 KB** direkt in den HTTP-Response-Stream übertragen.
2. **Durchgängige HTTP-Range-Unterstützung (RFC 9110):**
   - Der Endpunkt `GET /api/v1/media/{id}/stream` wertet den `Range`-Header (z. B. `Range: bytes=0-65535`) aus.
   - Bei gültigem Byte-Bereich wird dieser direkt als `GetObjectRequest.Builder#range(...)` an den Object Storage weitergereicht und mit Status `206 Partial Content`, `Accept-Ranges: bytes`, `Content-Range` und exakter `Content-Length` beantwortet.
   - Ungültige Bereiche werden normgerecht mit `416 Range Not Satisfiable` abgewiesen.
3. **Upload-Streaming:**
   - Auch beim Hochladen neuer Dateien (`POST /api/v1/media`) wird der `MultipartFile#getInputStream` direkt als Stream an den Object Storage übergeben.

## Konsequenzen

- **Positiv:** Konstanter, minimaler Heap-Bedarf (~64 KB Puffer pro aktivem Request) unabhängig von der Dateigröße; sofortiges Anspringen beliebiger Videopositionen (Seeking) und gezieltes Nachladen einzelner PDF-Seiten.
- **Negativ / Trade-off:** Erfordert sauberes Schließen des S3-InputStreams innerhalb des `StreamingResponseBody`-Callbacks (mittels `try-with-resources` sichergestellt).
