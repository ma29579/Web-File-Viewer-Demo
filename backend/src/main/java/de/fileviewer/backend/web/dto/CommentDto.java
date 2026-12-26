package de.fileviewer.backend.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;

@Schema(description = "Gespeicherter Kommentar zu einem Dokument oder Video.")
public record CommentDto(
        @Schema(description = "Eindeutige UUID des Kommentars.", example = "9b1deb4d-3b7d-4bad-9bdd-2b0d7b3dcb6d")
        UUID id,

        @Schema(description = "UUID des zugehörigen Medienobjekts.", example = "3fa85f64-5717-4562-b3fc-2c963f66afa6")
        UUID mediaObjectId,

        @Schema(description = "Anzeigename der Person, die den Kommentar ursprünglich erstellt hat.", example = "Anna Müller")
        String author,

        @Schema(description = "Aktueller Textinhalt des Kommentars.", example = "Bitte Abschnitt 2 zur Range-Verarbeitung beachten.")
        String content,

        @Schema(description = "Optionale PDF-Seitenzahl (1-basiert), auf die sich der Kommentar bezieht.", example = "2", nullable = true)
        Integer pageNumber,

        @Schema(description = "Optionaler Video-Zeitstempel in Sekunden, auf den sich der Kommentar bezieht.", example = "4", nullable = true)
        Integer videoTimestampSeconds,

        @Schema(description = "Erstellungszeitpunkt (UTC).", example = "2026-12-26T09:00:00Z")
        Instant createdAt,

        @Schema(description = "Zeitpunkt der letzten Bearbeitung (UTC).", example = "2026-12-26T09:15:00Z")
        Instant updatedAt,

        @Schema(description = "Gibt an, ob der Kommentar nach der Erstellung bearbeitet wurde.", example = "true")
        boolean edited
) {
}
