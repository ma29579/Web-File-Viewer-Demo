package de.fileviewer.backend;

import de.fileviewer.backend.config.AppProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties(AppProperties.class)
public class FileViewerApplication {

    public static void main(String[] args) {
        SpringApplication.run(FileViewerApplication.class, args);
    }
}
