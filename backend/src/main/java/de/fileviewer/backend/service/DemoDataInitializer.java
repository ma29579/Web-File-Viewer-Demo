package de.fileviewer.backend.service;

import de.fileviewer.backend.domain.MediaType;
import de.fileviewer.backend.repository.MediaObjectRepository;
import de.fileviewer.backend.storage.ObjectStoragePort;
import de.fileviewer.backend.web.dto.CreateCommentRequest;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Types;
import java.util.List;
import java.util.UUID;
import org.apache.pdfbox.Loader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@ConditionalOnProperty(name = "app.seed-demo-data", havingValue = "true")
public class DemoDataInitializer implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(DemoDataInitializer.class);

    private record Fixture(UUID id, String title, Integer duration, String previousFileName) {
        String fileName() {
            return id + (duration == null ? ".pdf" : ".mp4");
        }
    }

    private static final List<Fixture> FIXTURES = List.of(
            new Fixture(UUID.fromString("1fff3f18-bec2-47f9-94d3-4e2f15025b89"), "Flusspferd – Wikipedia", null, null),
            new Fixture(UUID.fromString("e4665303-fc51-4719-a180-ef9460c80e76"), "Nürnberg – Wikipedia", null, null),
            new Fixture(UUID.fromString("24f57ac4-79a6-4039-a119-d5167d91d3d8"), "Nilpferde im Wasser", 6, "nilpferde.mp4"),
            new Fixture(UUID.fromString("bb590e6b-ad90-4296-8870-e0d64b98dd73"), "Giraffen in der Savanne", 6, "giraffen.mp4")
    );

    private final Path directory;
    private final ObjectStoragePort storage;
    private final MediaObjectRepository media;
    private final JdbcClient jdbc;
    private final CommentService comments;

    public DemoDataInitializer(@Value("${app.testdata-directory}") String directory, ObjectStoragePort storage,
                               MediaObjectRepository media, JdbcClient jdbc, CommentService comments) {
        this.directory = Path.of(directory).toAbsolutePath().normalize();
        this.storage = storage;
        this.media = media;
        this.jdbc = jdbc;
        this.comments = comments;
    }

    @Override
    @Transactional(rollbackFor = IOException.class)
    public void run(ApplicationArguments args) throws IOException {
        storage.ensureBucketExists();
        for (Fixture fixture : FIXTURES) importFixture(fixture);
        log.info("{} Testmedien aus {} verfügbar", FIXTURES.size(), directory);
    }

    private void importFixture(Fixture fixture) throws IOException {
        Path source = directory.resolve(fixture.fileName());
        long size = Files.size(source);
        String key = "testdata/" + fixture.fileName();
        boolean pdf = fixture.fileName().endsWith(".pdf");
        String contentType = pdf ? "application/pdf" : "video/mp4";
        var existing = media.findById(fixture.id());
        boolean needsRename = fixture.previousFileName() != null && existing.isPresent()
                && existing.get().getObjectKey().equals("testdata/" + fixture.previousFileName())
                && existing.get().getFileName().equals(fixture.previousFileName());
        if (existing.isPresent() && ((!needsRename && !key.equals(existing.get().getObjectKey())) || size != existing.get().getSizeBytes())) {
            throw new IllegalStateException("Die Test-ID " + fixture.id() + " gehört bereits zu einer anderen Datei.");
        }

        if (!storage.exists(key)) {
            try (var input = Files.newInputStream(source)) {
                storage.putObject(key, contentType, size, input);
            }
        }
        if (needsRename) {
            jdbc.sql("UPDATE media_objects SET file_name = :name, object_key = :key WHERE id = :id")
                    .param("name", fixture.fileName()).param("key", key).param("id", fixture.id()).update();
        }
        if (existing.isPresent()) return;

        Integer pages = null;
        if (pdf) {
            try (var document = Loader.loadPDF(source.toFile())) {
                pages = document.getNumberOfPages();
            }
        }
        // Only the winning insert creates a sample comment, including on concurrent starts.
        int inserted = jdbc.sql("""
                INSERT INTO media_objects (id, title, media_type, content_type, file_name, object_key,
                                           size_bytes, page_count, duration_seconds, created_at)
                VALUES (:id, :title, :type, :mime, :name, :key, :size, :pages, :duration, CURRENT_TIMESTAMP)
                ON CONFLICT DO NOTHING
                """)
                .param("id", fixture.id()).param("title", fixture.title())
                .param("type", (pdf ? MediaType.DOCUMENT : MediaType.VIDEO).name()).param("mime", contentType)
                .param("name", fixture.fileName()).param("key", key).param("size", size)
                .param("pages", pages, Types.INTEGER).param("duration", fixture.duration(), Types.INTEGER).update();
        if (inserted == 1) {
            comments.createComment(fixture.id(), new CreateCommentRequest("Demo", "Beispielkommentar zu „" + fixture.title() + "“.",
                    pdf ? 1 : null, pdf ? null : 0));
        }
    }
}
