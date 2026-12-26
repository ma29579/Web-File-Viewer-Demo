package de.fileviewer.backend;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import de.fileviewer.backend.domain.MediaObject;
import de.fileviewer.backend.domain.MediaType;
import de.fileviewer.backend.repository.MediaObjectRepository;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CommentAuditIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MediaObjectRepository mediaObjectRepository;

    private final JsonMapper objectMapper = JsonMapper.builder().build();

    @Test
    void tracksCreateUpdateAndDeleteAcrossUsersInAuditTrail() throws Exception {
        UUID mediaId = UUID.randomUUID();
        mediaObjectRepository.save(new MediaObject(
                mediaId,
                "Prüfdokument Kommentare",
                "Testobjekt für Audit-Log",
                de.fileviewer.backend.domain.MediaType.DOCUMENT,
                "application/pdf",
                "pruefdokument.pdf",
                "documents/" + mediaId + "/pruefdokument.pdf",
                1024L,
                3,
                null,
                Instant.now()
        ));

        try {
            // 1. Nutzerin A legt Kommentar an
            String createdJson = mockMvc.perform(post("/api/v1/media/{mediaId}/comments", mediaId)
                            .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "author": "Nutzerin A",
                                      "content": "Erster Entwurf des Prüfvermerks",
                                      "pageNumber": 2
                                    }
                                    """))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.author").value("Nutzerin A"))
                    .andExpect(jsonPath("$.edited").value(false))
                    .andExpect(jsonPath("$.pageNumber").value(2))
                    .andReturn()
                    .getResponse()
                    .getContentAsString();

            JsonNode createdNode = objectMapper.readTree(createdJson);
            String commentId = createdNode.get("id").asText();

            // 2. Nutzer B sieht und bearbeitet den Kommentar
            mockMvc.perform(put("/api/v1/media/{mediaId}/comments/{commentId}", mediaId, commentId)
                            .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "actor": "Nutzer B",
                                      "content": "Überarbeiteter Prüfvermerk nach Abstimmung"
                                    }
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.author").value("Nutzerin A"))
                    .andExpect(jsonPath("$.content").value("Überarbeiteter Prüfvermerk nach Abstimmung"))
                    .andExpect(jsonPath("$.edited").value(true));

            // 3. Nutzerin C löscht den Kommentar
            mockMvc.perform(delete("/api/v1/media/{mediaId}/comments/{commentId}", mediaId, commentId)
                            .param("actor", "Nutzerin C"))
                    .andExpect(status().isNoContent());

            // Aktive Kommentarliste ist nun leer
            mockMvc.perform(get("/api/v1/media/{mediaId}/comments", mediaId))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(0)));

            // 4. Vollständige Änderungshistorie des gelöschten Kommentars ist lückenlos erhalten
            mockMvc.perform(get("/api/v1/media/{mediaId}/comments/{commentId}/audit", mediaId, commentId))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(3)))
                    .andExpect(jsonPath("$[0].action").value("CREATED"))
                    .andExpect(jsonPath("$[0].actor").value("Nutzerin A"))
                    .andExpect(jsonPath("$[0].newContent").value("Erster Entwurf des Prüfvermerks"))
                    .andExpect(jsonPath("$[1].action").value("UPDATED"))
                    .andExpect(jsonPath("$[1].actor").value("Nutzer B"))
                    .andExpect(jsonPath("$[1].previousContent").value("Erster Entwurf des Prüfvermerks"))
                    .andExpect(jsonPath("$[1].newContent").value("Überarbeiteter Prüfvermerk nach Abstimmung"))
                    .andExpect(jsonPath("$[2].action").value("DELETED"))
                    .andExpect(jsonPath("$[2].actor").value("Nutzerin C"))
                    .andExpect(jsonPath("$[2].previousContent").value("Überarbeiteter Prüfvermerk nach Abstimmung"));
        } finally {
            mediaObjectRepository.deleteById(mediaId);
        }
    }
}
