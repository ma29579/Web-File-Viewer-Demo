package de.fileviewer.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import de.fileviewer.backend.config.AppProperties;
import de.fileviewer.backend.storage.ByteRange;
import de.fileviewer.backend.storage.S3ObjectStorageAdapter;
import de.fileviewer.backend.storage.StoredObjectStream;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.http.AbortableInputStream;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;

class S3ObjectStorageAdapterTest {

    @Test
    void delegatesByteRangeDirectlyToS3GetObjectStream() throws Exception {
        S3Client s3Client = mock(S3Client.class);
        AppProperties props = new AppProperties(
                new AppProperties.Cors(List.of("http://localhost:4200")),
                false,
                new AppProperties.Storage(
                        "s3",
                        65_536,
                        null,
                        new AppProperties.S3("http://localhost:9000", "eu-central-1", "key", "secret", "file-viewer-media", true)
                )
        );

        byte[] chunk = "%PDF-1.7".getBytes(StandardCharsets.US_ASCII);
        GetObjectResponse s3Meta = GetObjectResponse.builder()
                .contentLength((long) chunk.length)
                .contentType("application/pdf")
                .eTag("\"etag-123\"")
                .build();
        ResponseInputStream<GetObjectResponse> responseStream = new ResponseInputStream<>(
                s3Meta,
                AbortableInputStream.create(new ByteArrayInputStream(chunk))
        );

        when(s3Client.getObject(any(GetObjectRequest.class))).thenReturn(responseStream);

        S3ObjectStorageAdapter adapter = new S3ObjectStorageAdapter(s3Client, props);
        ByteRange range = new ByteRange(0, 7, 4096);

        StoredObjectStream result = adapter.openStream("documents/test.pdf", Optional.of(range));

        ArgumentCaptor<GetObjectRequest> captor = ArgumentCaptor.forClass(GetObjectRequest.class);
        verify(s3Client).getObject(captor.capture());

        assertThat(captor.getValue().bucket()).isEqualTo("file-viewer-media");
        assertThat(captor.getValue().key()).isEqualTo("documents/test.pdf");
        assertThat(captor.getValue().range()).isEqualTo("bytes=0-7");
        assertThat(result.contentLength()).isEqualTo(8);
        assertThat(result.eTag()).isEqualTo("\"etag-123\"");
        try (var in = result.inputStream()) {
            assertThat(in.readAllBytes()).isEqualTo(chunk);
        }
    }
}
