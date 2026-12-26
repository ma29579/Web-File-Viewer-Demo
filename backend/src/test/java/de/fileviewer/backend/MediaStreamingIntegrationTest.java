package de.fileviewer.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.head;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import de.fileviewer.backend.domain.MediaObject;
import de.fileviewer.backend.domain.MediaType;
import de.fileviewer.backend.repository.MediaObjectRepository;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class MediaStreamingIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MediaObjectRepository mediaObjectRepository;

    @Test
    void listsSeededDocumentsAndVideosWithBackendTitles() throws Exception {
        mockMvc.perform(get("/api/v1/media"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()", greaterThanOrEqualTo(4)))
                .andExpect(jsonPath("$[0].title").isNotEmpty())
                .andExpect(jsonPath("$[0].streamUrl").isNotEmpty());

        mockMvc.perform(get("/api/v1/media").param("type", "DOCUMENT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()", greaterThanOrEqualTo(2)));

        mockMvc.perform(get("/api/v1/media").param("type", "VIDEO"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()", greaterThanOrEqualTo(2)));
    }

    @Test
    void streamsPartialByteRangesAndFullContentFromObjectStorage() throws Exception {
        List<MediaObject> docs = mediaObjectRepository.findByMediaTypeOrderByCreatedAtAsc(MediaType.DOCUMENT);
        assertThat(docs).isNotEmpty();
        MediaObject pdf = docs.getFirst();

        // HEAD Probe prüft Accept-Ranges
        mockMvc.perform(head("/api/v1/media/{id}/stream", pdf.getId()))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCEPT_RANGES, "bytes"))
                .andExpect(header().longValue(HttpHeaders.CONTENT_LENGTH, pdf.getSizeBytes()));

        // Partial Range Request (erste 64 Bytes eines PDFs beginnen mit %PDF-)
        MvcResult asyncRange = mockMvc.perform(get("/api/v1/media/{id}/stream", pdf.getId())
                        .header(HttpHeaders.RANGE, "bytes=0-63"))
                .andExpect(request().asyncStarted())
                .andReturn();

        byte[] partialBytes = mockMvc.perform(asyncDispatch(asyncRange))
                .andExpect(status().isPartialContent())
                .andExpect(header().string(HttpHeaders.ACCEPT_RANGES, "bytes"))
                .andExpect(header().string(HttpHeaders.CONTENT_RANGE, "bytes 0-63/" + pdf.getSizeBytes()))
                .andExpect(header().longValue(HttpHeaders.CONTENT_LENGTH, 64))
                .andReturn()
                .getResponse()
                .getContentAsByteArray();

        assertThat(partialBytes).hasSize(64);
        assertThat(new String(partialBytes, 0, 5, StandardCharsets.US_ASCII)).isEqualTo("%PDF-");

        // Ungültiger Range -> 416 Range Not Satisfiable
        mockMvc.perform(get("/api/v1/media/{id}/stream", pdf.getId())
                        .header(HttpHeaders.RANGE, "bytes=" + (pdf.getSizeBytes() + 100) + "-" + (pdf.getSizeBytes() + 200)))
                .andExpect(status().isRequestedRangeNotSatisfiable())
                .andExpect(header().string(HttpHeaders.CONTENT_RANGE, "bytes */" + pdf.getSizeBytes()));
    }

    @Test
    void uploadsValidMediaAndRejectsUnsupportedFileFormats() throws Exception {
        MockMultipartFile validMp4 = new MockMultipartFile(
                "file",
                "schulung.mp4",
                "video/mp4",
                new byte[]{0, 0, 0, 24, 'f', 't', 'y', 'p', 'm', 'p', '4', '2'}
        );

        mockMvc.perform(multipart("/api/v1/media")
                        .file(validMp4)
                        .param("title", "Schulungsvideo Q4")
                        .param("description", "Kurzes Testvideo"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Schulungsvideo Q4"))
                .andExpect(jsonPath("$.mediaType").value("VIDEO"));

        MockMultipartFile invalidTxt = new MockMultipartFile(
                "file",
                "notizen.txt",
                "text/plain",
                "Hallo Welt".getBytes(StandardCharsets.UTF_8)
        );

        mockMvc.perform(multipart("/api/v1/media")
                        .file(invalidTxt)
                        .param("title", "Ungültige Textdatei"))
                .andExpect(status().isBadRequest());
    }
}
