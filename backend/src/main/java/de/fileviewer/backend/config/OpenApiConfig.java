package de.fileviewer.backend.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.tags.Tag;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI fileViewerOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Web-File-Viewer REST API")
                        .version("1.0.0")
                        .description("""
                                Vollständige REST-API des Web-File-Viewers zur effizienten Betrachtung von PDF-Dokumenten \
                                und MP4-Videos im Browser sowie zur kollaborativen Kommentierung inklusive lückenlosem Änderungsprotokoll.

                                **Architekturmerkmale:**
                                - **Speicherschonendes Streaming (`dev-02`, `dev-03`):** Mediendateien werden über HTTP-Range-Requests (`206 Partial Content`) in kleinen Puffern direkt aus dem Object Storage gestreamt, ohne die Datei im JVM-Heap abzulegen.
                                - **Schnellanzeige (`user-01`, `dev-04`):** Unterstützt Byte-Range-Abrufe für PDF.js (seitenweises Lazy-Loading) und HTML5-Video-Streaming für Anzeigebeginn unter einer Sekunde.
                                - **Kollaborative Kommentare & Audit-Log (`user-02`):** Erstellen, Bearbeiten und Löschen von Kommentaren mit unveränderlicher Revisionshistorie in PostgreSQL.
                                """)
                        .contact(new Contact()
                                .name("Web-File-Viewer Engineering Team")
                                .email("dev@fileviewer.local"))
                        .license(new License()
                                .name("MIT License")))
                .tags(List.of(
                        new Tag()
                                .name("Medien & Streaming")
                                .description("Verwaltung von PDF-Dokumenten und MP4-Videos inklusive Metadaten-Abruf, Upload und speicherschonendem Byte-Range-Streaming aus dem Object Storage."),
                        new Tag()
                                .name("Kommentare & Änderungsprotokoll")
                                .description("Kollaboratives Erstellen, Bearbeiten und Löschen von Objektkommentaren sowie lückenloser Abruf der protokollierten Änderungshistorie (Audit-Trail).")
                ));
    }
}
