package de.fileviewer.backend.web.dto;

import de.fileviewer.backend.domain.MediaType;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;

@Schema(description = "Metadaten eines im System gespeicherten Dokuments (PDF) oder Videos (MP4) inklusive Streaming-Endpunkt.")
public record MediaObjectDto(
        @Schema(description = "Eindeutige UUID des Medienobjekts.", example = "3fa85f64-5717-4562-b3fc-2c963f66afa6")
        UUID id,

        @Schema(description = "Vom Backend vorgegebener Anzeigetitel des Dokuments oder Videos.", example = "Architektur-Spezifikation v2.4")
        String title,

        @Schema(description = "Optionale fachliche Kurzbeschreibung des Inhalts.", example = "Technische Spezifikation der Streaming- und Speicherarchitektur.")
        String description,

        @Schema(description = "Klassifikation des Objekts: DOCUMENT (PDF) oder VIDEO (MP4).", example = "DOCUMENT")
        MediaType mediaType,

        @Schema(description = "MIME-Content-Type der Datei.", example = "application/pdf")
        String contentType,

        @Schema(description = "Ursprünglicher Dateiname.", example = "architektur-spezifikation.pdf")
        String fileName,

        @Schema(description = "Dateigröße in Bytes.", example = "248912")
        long sizeBytes,

        @Schema(description = "Seitenanzahl bei PDF-Dokumenten (null bei Videos).", example = "8", nullable = true)
        Integer pageCount,

        @Schema(description = "Spieldauer in Sekunden bei MP4-Videos (null bei Dokumenten).", example = "10", nullable = true)
        Integer durationSeconds,

        @Schema(description = "Anzahl der aktuell sichtbaren Kommentare zu diesem Objekt.", example = "2")
        long commentCount,

        @Schema(description = "Relativer REST-API-Pfad zum Byte-Range-fähigen Streaming der Datei.", example = "/api/v1/media/3fa85f64-5717-4562-b3fc-2c963f66afa6/stream")
        String streamUrl,

        @Schema(description = "Zeitpunkt der Bereitstellung im System (UTC).", example = "2026-12-26T08:30:00Z")
        Instant createdAt
) {
}
