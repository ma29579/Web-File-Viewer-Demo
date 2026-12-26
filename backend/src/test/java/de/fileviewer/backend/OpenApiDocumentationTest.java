package de.fileviewer.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class OpenApiDocumentationTest {

    @Autowired
    private MockMvc mockMvc;

    private final JsonMapper objectMapper = JsonMapper.builder().build();

    @Test
    void exposesDetailedOpenApiDescriptionsForEveryRestEndpoint() throws Exception {
        String apiDocsJson = mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);

        JsonNode root = objectMapper.readTree(apiDocsJson);
        assertThat(root.path("info").path("title").asText()).isEqualTo("Web-File-Viewer REST API");
        assertThat(root.path("info").path("description").asText()).isNotBlank();

        JsonNode paths = root.path("paths");
        assertThat(paths.size()).isGreaterThanOrEqualTo(6);

        paths.properties().forEach(pathEntry -> {
            String pathName = pathEntry.getKey();
            pathEntry.getValue().properties().forEach(opEntry -> {
                String httpMethod = opEntry.getKey();
                JsonNode operation = opEntry.getValue();
                assertThat(operation.path("summary").asText())
                        .as("Summary für %s %s", httpMethod, pathName)
                        .isNotBlank();
                assertThat(operation.path("description").asText())
                        .as("Description für %s %s", httpMethod, pathName)
                        .isNotBlank();
            });
        });
    }
}
