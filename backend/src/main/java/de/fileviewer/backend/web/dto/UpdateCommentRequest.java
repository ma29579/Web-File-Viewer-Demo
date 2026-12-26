package de.fileviewer.backend.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Anfrage zum Bearbeiten eines bestehenden Kommentars inklusive Angabe der bearbeitenden Person für das Änderungsprotokoll.")
public record UpdateCommentRequest(
        @Schema(description = "Name der Person, die die Änderung vornimmt (wird im Audit-Log protokolliert).", example = "Markus Weber", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank(message = "Bearbeitende Person (actor) darf nicht leer sein.")
        @Size(max = 120, message = "Name darf maximal 120 Zeichen lang sein.")
        String actor,

        @Schema(description = "Aktualisierter Kommentartext.", example = "Geprüft und freigegeben durch Fachabteilung.", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank(message = "Kommentartext darf nicht leer sein.")
        @Size(max = 4000, message = "Kommentartext darf maximal 4000 Zeichen lang sein.")
        String content
) {
}
