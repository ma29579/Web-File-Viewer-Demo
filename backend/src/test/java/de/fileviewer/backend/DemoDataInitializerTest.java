package de.fileviewer.backend;

import static org.assertj.core.api.Assertions.assertThat;

import de.fileviewer.backend.repository.CommentRepository;
import de.fileviewer.backend.repository.MediaObjectRepository;
import de.fileviewer.backend.service.DemoDataInitializer;
import de.fileviewer.backend.storage.ObjectStoragePort;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
class DemoDataInitializerTest {
    @Autowired DemoDataInitializer importer;
    @Autowired MediaObjectRepository media;
    @Autowired CommentRepository comments;
    @Autowired ObjectStoragePort storage;
    @Value("${app.testdata-directory}") Path directory;

    @Test
    void restoresMissingObjectWithoutDuplicatingMediaOrComments() throws Exception {
        var id = UUID.fromString("1fff3f18-bec2-47f9-94d3-4e2f15025b89");
        var pdf = media.findById(id).orElseThrow();
        long mediaCount = media.count();
        long commentCount = comments.countByMediaObjectId(id);
        storage.deleteObject(pdf.getObjectKey());
        importer.run(null);
        importer.run(null);
        assertThat(media.count()).isEqualTo(mediaCount);
        assertThat(comments.countByMediaObjectId(id)).isEqualTo(commentCount);
        try (var source = Files.newInputStream(directory.resolve(pdf.getFileName()));
             var restored = storage.openIfPresent(pdf.getObjectKey()).orElseThrow().inputStream()) {
            assertThat(restored).hasSameContentAs(source);
        }
    }
}
