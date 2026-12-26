package de.fileviewer.backend.web;

import de.fileviewer.backend.service.CommentService;
import de.fileviewer.backend.web.dto.CommentAuditEntryDto;
import de.fileviewer.backend.web.dto.CommentDto;
import de.fileviewer.backend.web.dto.CreateCommentRequest;
import de.fileviewer.backend.web.dto.UpdateCommentRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/media/{mediaId}/comments")
@Tag(name = "Kommentare & Änderungsprotokoll")
public class CommentController {

    private final CommentService commentService;

    public CommentController(CommentService commentService) {
        this.commentService = commentService;
    }

    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            summary = "Alle aktiven Kommentare zu einem Objekt abrufen",
            description = "Liefert sämtliche gespeicherten, aktuell sichtbaren Kommentare eines Dokuments oder Videos in chronologischer Reihenfolge für alle Nutzer:innen."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Kommentarliste erfolgreich abgerufen.",
                    content = @Content(array = @ArraySchema(schema = @Schema(implementation = CommentDto.class)))
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Zugehöriges Medienobjekt wurde nicht gefunden.",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))
            )
    })
    public List<CommentDto> listComments(
            @Parameter(description = "UUID des Dokuments oder Videos.", required = true)
            @PathVariable UUID mediaId
    ) {
        return commentService.listComments(mediaId);
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            summary = "Neuen Kommentar zu einem Dokument oder Video erstellen",
            description = """
                    Speichert einen neuen Kommentar zu dem angegebenen Medienobjekt und protokolliert die Erstellung \
                    (`CREATED`) automatisch im unveränderlichen Änderungsprotokoll. Optional kann eine PDF-Seitenzahl \
                    oder ein Video-Zeitstempel hinterlegt werden.
                    """
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "201",
                    description = "Kommentar erfolgreich gespeichert und protokolliert.",
                    content = @Content(schema = @Schema(implementation = CommentDto.class))
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Ungültige Eingabedaten (z. B. leerer Text oder fehlender Autor).",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Medienobjekt wurde nicht gefunden.",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))
            )
    })
    public ResponseEntity<CommentDto> createComment(
            @Parameter(description = "UUID des Dokuments oder Videos.", required = true)
            @PathVariable UUID mediaId,
            @Valid @RequestBody CreateCommentRequest request
    ) {
        CommentDto created = commentService.createComment(mediaId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping(value = "/{commentId}", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            summary = "Bestehenden Kommentar bearbeiten",
            description = """
                    Aktualisiert den Text eines bestehenden Kommentars (auch durch andere Nutzer:innen möglich) und \
                    erzeugt automatisch einen `UPDATED`-Eintrag im Änderungsprotokoll inklusive des vorherigen und \
                    neuen Textes sowie der handelnden Person (`actor`).
                    """
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Kommentar erfolgreich aktualisiert und Änderung protokolliert.",
                    content = @Content(schema = @Schema(implementation = CommentDto.class))
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Ungültige Eingabedaten.",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Medienobjekt oder Kommentar nicht gefunden.",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))
            )
    })
    public CommentDto updateComment(
            @Parameter(description = "UUID des Dokuments oder Videos.", required = true)
            @PathVariable UUID mediaId,
            @Parameter(description = "UUID des zu bearbeitenden Kommentars.", required = true)
            @PathVariable UUID commentId,
            @Valid @RequestBody UpdateCommentRequest request
    ) {
        return commentService.updateComment(mediaId, commentId, request);
    }

    @DeleteMapping(value = "/{commentId}")
    @Operation(
            summary = "Kommentar löschen",
            description = """
                    Entfernt einen sichtbaren Kommentar vom Objekt (auch durch andere Nutzer:innen möglich) und legt \
                    gleichzeitig einen `DELETED`-Eintrag mit dem zuletzt gültigen Text und dem Namen der löschenden \
                    Person (`actor`) im Änderungsprotokoll ab, sodass die Löschung dauerhaft nachvollziehbar bleibt.
                    """
    )
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Kommentar erfolgreich gelöscht und Löschvorgang protokolliert."),
            @ApiResponse(
                    responseCode = "404",
                    description = "Medienobjekt oder Kommentar nicht gefunden.",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))
            )
    })
    public ResponseEntity<Void> deleteComment(
            @Parameter(description = "UUID des Dokuments oder Videos.", required = true)
            @PathVariable UUID mediaId,
            @Parameter(description = "UUID des zu löschenden Kommentars.", required = true)
            @PathVariable UUID commentId,
            @Parameter(description = "Name der Person, die die Löschung durchführt (für das Änderungsprotokoll).", example = "Sabine Klein")
            @RequestParam(name = "actor", defaultValue = "Anonyme:r Nutzer:in") String actor
    ) {
        commentService.deleteComment(mediaId, commentId, actor);
        return ResponseEntity.noContent().build();
    }

    @GetMapping(value = "/audit", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            summary = "Vollständiges Kommentar-Änderungsprotokoll eines Objekts abrufen",
            description = """
                    Liefert chronologisch absteigend alle protokollierten Kommentarereignisse (`CREATED`, `UPDATED`, `DELETED`) \
                    für das angegebene Dokument oder Video – einschließlich bereits gelöschter Kommentare sowie Vorher-/Nachher-Textwerten.
                    """
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Änderungsprotokoll erfolgreich geladen.",
                    content = @Content(array = @ArraySchema(schema = @Schema(implementation = CommentAuditEntryDto.class)))
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Medienobjekt nicht gefunden.",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))
            )
    })
    public List<CommentAuditEntryDto> listMediaAuditLog(
            @Parameter(description = "UUID des Dokuments oder Videos.", required = true)
            @PathVariable UUID mediaId
    ) {
        return commentService.listAuditForMedia(mediaId);
    }

    @GetMapping(value = "/{commentId}/audit", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            summary = "Änderungshistorie eines einzelnen Kommentars abrufen",
            description = "Liefert chronologisch aufsteigend sämtliche Revisionsschritte (`CREATED`, `UPDATED`, ggf. `DELETED`) eines spezifischen Kommentars."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Kommentarhistorie erfolgreich geladen.",
                    content = @Content(array = @ArraySchema(schema = @Schema(implementation = CommentAuditEntryDto.class)))
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Medienobjekt nicht gefunden.",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))
            )
    })
    public List<CommentAuditEntryDto> listSingleCommentAuditLog(
            @Parameter(description = "UUID des Dokuments oder Videos.", required = true)
            @PathVariable UUID mediaId,
            @Parameter(description = "UUID des Kommentars.", required = true)
            @PathVariable UUID commentId
    ) {
        return commentService.listAuditForComment(mediaId, commentId);
    }
}
