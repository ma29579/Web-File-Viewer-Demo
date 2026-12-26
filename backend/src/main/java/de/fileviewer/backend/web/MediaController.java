package de.fileviewer.backend.web;

import de.fileviewer.backend.domain.MediaObject;
import de.fileviewer.backend.domain.MediaType;
import de.fileviewer.backend.service.MediaService;
import de.fileviewer.backend.storage.ByteRange;
import de.fileviewer.backend.web.dto.MediaObjectDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaTypeFactory;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

import java.time.Duration;

@RestController
@RequestMapping("/api/v1/media")
@Tag(name = "Medien & Streaming")
public class MediaController {

    private final MediaService mediaService;

    public MediaController(MediaService mediaService) {
        this.mediaService = mediaService;
    }

    @GetMapping(produces = org.springframework.http.MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            summary = "Alle verfügbaren Dokumente und Videos auflisten",
            description = """
                    Liefert die Metadaten aller im System verfügbaren PDF-Dokumente und MP4-Videos inklusive des vom \
                    Backend vorgegebenen Titels (`title`), der Dateigröße, der Kommentaranzahl und der Streaming-URL. \
                    Über den optionalen Parameter `type` kann gezielt nach `DOCUMENT` oder `VIDEO` gefiltert werden. \
                    Es werden ausschließlich leichtgewichtige Metadaten übertragen, um Lazy-Loading im Frontend zu ermöglichen.
                    """
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Liste der verfügbaren Medienobjekte erfolgreich abgerufen.",
                    content = @Content(array = @ArraySchema(schema = @Schema(implementation = MediaObjectDto.class)))
            )
    })
    public List<MediaObjectDto> listMedia(
            @Parameter(description = "Optionaler Filter nach Medientyp (`DOCUMENT` für PDFs oder `VIDEO` für MP4-Videos).", example = "DOCUMENT")
            @RequestParam(name = "type", required = false) MediaType type
    ) {
        return mediaService.listMedia(Optional.ofNullable(type));
    }

    @GetMapping(value = "/{id}", produces = org.springframework.http.MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            summary = "Metadaten eines einzelnen Dokuments oder Videos abrufen",
            description = "Gibt sämtliche gespeicherten Metadaten (inklusive Backend-Titel, Dateigröße, Seitenanzahl und Streaming-Pfad) zu einer Objekt-UUID zurück."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Metadaten des Medienobjekts erfolgreich geladen.",
                    content = @Content(schema = @Schema(implementation = MediaObjectDto.class))
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Kein Medienobjekt unter dieser UUID vorhanden.",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))
            )
    })
    public MediaObjectDto getMediaById(
            @Parameter(description = "Eindeutige UUID des gesuchten Dokuments oder Videos.", required = true)
            @PathVariable UUID id
    ) {
        return mediaService.getMediaMetadata(id);
    }

    @RequestMapping(value = "/{id}/stream", method = RequestMethod.HEAD)
    @Operation(
            summary = "Streaming-Header und Range-Fähigkeit eines Medienobjekts prüfen (HEAD)",
            description = """
                    Liefert ausschließlich die HTTP-Header (`Accept-Ranges: bytes`, `Content-Length`, `Content-Type`) \
                    ohne Übertragung des Dateiinhalts. Wird u. a. von PDF.js genutzt, um vorab die Dateigröße für \
                    parallele Byte-Range-Abrufe der ersten Dokumentseite zu bestimmen.
                    """
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Header erfolgreich geliefert; Byte-Range-Streaming wird unterstützt.",
                    headers = {
                            @Header(name = HttpHeaders.ACCEPT_RANGES, description = "Kennzeichnet Byte-Range-Unterstützung (`bytes`)."),
                            @Header(name = HttpHeaders.CONTENT_LENGTH, description = "Gesamtgröße der Datei in Bytes.")
                    }
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Medienobjekt nicht gefunden.",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))
            )
    })
    public ResponseEntity<Void> headMediaStream(
            @Parameter(description = "Eindeutige UUID des Medienobjekts.", required = true)
            @PathVariable UUID id
    ) {
        MediaObject media = mediaService.findEntityOrThrow(id);
        HttpHeaders headers = buildCommonStreamHeaders(media, computeEntityTag(media));
        headers.setContentLength(media.getSizeBytes());
        return ResponseEntity.ok().headers(headers).build();
    }

    @GetMapping(value = "/{id}/stream")
    @Operation(
            summary = "Dokument (PDF) oder Video (MP4) speicherschonend aus dem Object Storage streamen",
            description = """
                    Streamt den Binärinhalt eines Dokuments oder Videos direkt aus dem Object Storage über einen \
                    konstanten 64-KB-Puffer (`StreamingResponseBody`), ohne die Datei vollständig in den JVM-Heap zu laden.

                    **Unterstützung für HTTP-Range-Requests (RFC 9110):**
                    - Ohne `Range`-Header antwortet der Endpunkt mit `200 OK` und streamt das gesamte Objekt.
                    - Mit `Range`-Header (z. B. `Range: bytes=0-65535`) wird exakt dieser Teilbereich aus dem Object Storage \
                      gelesen und mit `206 Partial Content` sowie `Content-Range` ausgeliefert. Dadurch können sowohl die \
                      erste PDF-Seite als auch der Videostart in unter einer Sekunde erfolgen.
                    """
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Vollständiger Objekt-Stream wird übertragen.",
                    headers = {
                            @Header(name = HttpHeaders.ACCEPT_RANGES, description = "Wert `bytes` signalisiert Range-Fähigkeit."),
                            @Header(name = HttpHeaders.CONTENT_LENGTH, description = "Anzahl der übertragenen Bytes.")
                    }
            ),
            @ApiResponse(
                    responseCode = "206",
                    description = "Angeforderter Teilbereich (Byte-Range) wird als Stream übertragen.",
                    headers = {
                            @Header(name = HttpHeaders.CONTENT_RANGE, description = "Übertragener Bereich im Format `bytes start-end/total`.")
                    }
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Medienobjekt nicht gefunden.",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))
            ),
            @ApiResponse(
                    responseCode = "416",
                    description = "Angeforderter Byte-Range liegt außerhalb der Dateigröße.",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))
            )
    })
    public ResponseEntity<StreamingResponseBody> streamMedia(
            @Parameter(description = "Eindeutige UUID des zu streamenden Dokuments oder Videos.", required = true)
            @PathVariable UUID id,

            @Parameter(description = "Optionaler HTTP-Range-Header gemäß RFC 9110, z. B. `bytes=0-65535`.", example = "bytes=0-65535")
            @RequestHeader(value = HttpHeaders.RANGE, required = false) String rangeHeader
    ) {
        MediaService.StreamPrepared prepared = mediaService.prepareStream(id, rangeHeader);
        MediaObject media = prepared.mediaObject();
        HttpHeaders headers = buildCommonStreamHeaders(media, computeEntityTag(media));
        headers.setContentLength(prepared.contentLength());

        if (prepared.byteRange().isPresent()) {
            ByteRange range = prepared.byteRange().get();
            headers.set(HttpHeaders.CONTENT_RANGE, range.toContentRangeHeader());
            return ResponseEntity.status(HttpStatus.PARTIAL_CONTENT)
                    .headers(headers)
                    .body(prepared.body());
        }

        return ResponseEntity.ok()
                .headers(headers)
                .body(prepared.body());
    }

    @PostMapping(
            consumes = org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE,
            produces = org.springframework.http.MediaType.APPLICATION_JSON_VALUE
    )
    @Operation(
            summary = "Neues PDF-Dokument oder MP4-Video hochladen",
            description = """
                    Nimmt eine PDF- oder MP4-Datei per `multipart/form-data` entgegen, streamt die Binärdaten in den \
                    Object Storage und legt die zugehörigen Metadaten inklusive des Titels in PostgreSQL an.
                    """
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "201",
                    description = "Datei erfolgreich gespeichert und Metadaten angelegt.",
                    content = @Content(schema = @Schema(implementation = MediaObjectDto.class))
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Ungültige Datei oder nicht unterstütztes Dateiformat (nur PDF und MP4 erlaubt).",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))
            )
    })
    public ResponseEntity<MediaObjectDto> uploadMedia(
            @Parameter(description = "Anzeigetitel des Dokuments oder Videos (falls leer, wird der Dateiname verwendet).", example = "Quartalsbericht Q4/2026")
            @RequestParam(name = "title", required = false) String title,

            @Parameter(description = "Optionale Beschreibung des hochgeladenen Objekts.", example = "Finanz- und Projektkennzahlen des vierten Quartals.")
            @RequestParam(name = "description", required = false) String description,

            @Parameter(description = "Hochzuladende PDF- oder MP4-Datei.", required = true)
            @RequestPart("file") MultipartFile file
    ) {
        MediaObjectDto created = mediaService.uploadMedia(title, description, file);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    private String computeEntityTag(MediaObject media) {
        return "\"" + media.getId() + "-" + media.getSizeBytes() + "\"";
    }

    private HttpHeaders buildCommonStreamHeaders(MediaObject media, String eTag) {
        HttpHeaders headers = new HttpHeaders();
        org.springframework.http.MediaType resolvedType = org.springframework.http.MediaType.parseMediaType(media.getContentType());
        headers.setContentType(MediaTypeFactory.getMediaType(media.getFileName()).orElse(resolvedType));
        headers.set(HttpHeaders.ACCEPT_RANGES, "bytes");
        headers.setContentDisposition(ContentDisposition.inline()
                .filename(media.getFileName(), StandardCharsets.UTF_8)
                .build());
        headers.setCacheControl(CacheControl.maxAge(Duration.ofHours(1)).cachePublic());
        if (eTag != null && !eTag.isBlank()) {
            headers.set(HttpHeaders.ETAG, eTag);
        }
        return headers;
    }
}
