package de.fileviewer.backend.web.dto;

import de.fileviewer.backend.domain.AuditAction;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;

@Schema(description = "Unveränderlicher Protokolleintrag einer Kommentaraktion (Erstellung, Bearbeitung oder Löschung).")
public record CommentAuditEntryDto(
        @Schema(description = "Eindeutige UUID des Protokolleintrags.", example = "1c2e3f4a-5b6c-7d8e-9f0a-1b2c3d4e5f60")
        UUID id,

        @Schema(description = "UUID des betroffenen Kommentars (bleibt auch nach Löschung nachvollziehbar).", example = "9b1deb4d-3b7d-4bad-9bdd-2b0d7b3dcb6d")
        UUID commentId,

        @Schema(description = "UUID des zugehörigen Medienobjekts.", example = "3fa85f64-5717-4562-b3fc-2c963f66afa6")
        UUID mediaObjectId,

        @Schema(description = "Art der protokollierten Änderung: CREATED, UPDATED oder DELETED.", example = "UPDATED")
        AuditAction action,

        @Schema(description = "Name der Person, die diese Aktion durchgeführt hat.", example = "Markus Weber")
        String actor,

        @Schema(description = "Vorheriger Kommentartext (null bei CREATED).", example = "Entwurf prüfen", nullable = true)
        String previousContent,

        @Schema(description = "Neuer Kommentartext (null bei DELETED).", example = "Entwurf final geprüft und bestätigt", nullable = true)
        String newContent,

        @Schema(description = "Exakter Zeitstempel der Änderung (UTC).", example = "2026-12-26T09:15:00Z")
        Instant occurredAt
) {
}
