package de.fileviewer.backend.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Anfrage zum Anlegen eines neuen Kommentars zu einem angezeigten Objekt.")
public record CreateCommentRequest(
        @Schema(description = "Name der verfassenden Person.", example = "Anna Müller", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank(message = "Autor darf nicht leer sein.")
        @Size(max = 120, message = "Autor darf maximal 120 Zeichen lang sein.")
        String author,

        @Schema(description = "Inhalt des Kommentars.", example = "Die Kennzahlen auf Seite 2 stimmen mit dem Quartalsbericht überein.", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank(message = "Kommentartext darf nicht leer sein.")
        @Size(max = 4000, message = "Kommentartext darf maximal 4000 Zeichen lang sein.")
        String content,

        @Schema(description = "Optionale PDF-Seitenzahl (ab 1) als Kontextreferenz.", example = "2", nullable = true)
        @Min(value = 1, message = "Seitenzahl muss mindestens 1 sein.")
        Integer pageNumber,

        @Schema(description = "Optionaler Video-Zeitstempel in Sekunden (ab 0) als Kontextreferenz.", example = "5", nullable = true)
        @Min(value = 0, message = "Video-Zeitstempel darf nicht negativ sein.")
        Integer videoTimestampSeconds
) {
}
