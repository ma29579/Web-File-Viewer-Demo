package de.fileviewer.backend.web;

import de.fileviewer.backend.service.AnnotationService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import java.io.IOException;
import java.util.UUID;
import java.util.List;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping(value = "/api/v1/media/{id}/annotations", produces = AnnotationService.CONTENT_TYPE)
public class AnnotationController {
    private final AnnotationService annotations;

    public AnnotationController(AnnotationService annotations) { this.annotations = annotations; }

    @GetMapping
    @Operation(summary = "XFDF-Annotationen laden", description = "Liefert das separate Annotationsdokument des PDFs, vor dem ersten Speichern mit leerer Annotationsliste.")
    public byte[] get(@PathVariable UUID id) throws IOException {
        return annotations.get(id);
    }

    @GetMapping(value = "/audit", produces = "application/json")
    @Operation(summary = "Speicherprotokoll der PDF-Annotationen", description = "Liefert protokollierte XFDF-Speicherungen mit Person, UTC-Zeit und einsbasierter Seitenzahl, neueste zuerst.")
    public List<AnnotationService.SavedAnnotation> audit(@PathVariable UUID id) throws IOException {
        return annotations.audit(id);
    }

    @PutMapping(value = "/{annotationId}", consumes = "application/json")
    @Operation(summary = "Eine Markierung speichern", description = "Ergänzt einen Stempel oder Pfeil auf einer nullbasierten Seite in PDF-Koordinaten. Die Antwort enthält das aktualisierte XFDF; identische Wiederholungen sind idempotent.")
    public byte[] save(@PathVariable UUID id, @PathVariable UUID annotationId,
                       @Valid @RequestBody AnnotationService.Mark mark) throws IOException {
        return annotations.save(id, annotationId, mark);
    }
}
