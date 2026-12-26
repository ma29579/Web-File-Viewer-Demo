package de.fileviewer.backend;

import de.fileviewer.backend.domain.MediaType;
import de.fileviewer.backend.repository.MediaObjectRepository;
import de.fileviewer.backend.service.AnnotationService;
import de.fileviewer.backend.service.AnnotationService.Kind;
import de.fileviewer.backend.service.AnnotationService.Mark;
import de.fileviewer.backend.service.AnnotationService.Point;
import java.io.ByteArrayInputStream;
import java.util.UUID;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.fdf.FDFAnnotationLine;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
class AnnotationPersistenceTest {
    @Autowired AnnotationService annotations;
    @Autowired MediaObjectRepository media;

    @Test
    void repeatingSavePreservesOneInteroperableArrow() throws Exception {
        UUID pdf = media.findByMediaTypeOrderByCreatedAtAsc(MediaType.DOCUMENT).getFirst().getId();
        UUID id = UUID.randomUUID();
        var arrow = new Mark(Kind.ARROW, 0, new Point(10d, 20d), new Point(30d, 40d), "Anna Müller");
        var saved = annotations.save(pdf, id, arrow);
        assertThat(annotations.save(pdf, id, arrow)).isEqualTo(saved);
        assertThat(annotations.audit(pdf)).filteredOn(event -> event.annotationId().equals(id)).singleElement().satisfies(event -> {
            assertThat(event.actor()).isEqualTo("Anna Müller");
            assertThat(event.pageNumber()).isOne();
            assertThat(event.kind()).isEqualTo(Kind.ARROW);
            assertThat(event.occurredAt()).isNotNull();
        });
        try (var xfdf = Loader.loadXFDF(new ByteArrayInputStream(annotations.get(pdf)))) {
            var matches = xfdf.getCatalog().getFDF().getAnnotations().stream()
                    .filter(a -> id.toString().equals(a.getName())).toList();
            assertThat(matches).hasSize(1);
            var line = (FDFAnnotationLine) matches.getFirst();
            assertThat(line.getLine()).containsExactly(10f, 20f, 30f, 40f);
            assertThat(line.getEndPointEndingStyle()).isEqualTo("ClosedArrow");
        }
    }
}
