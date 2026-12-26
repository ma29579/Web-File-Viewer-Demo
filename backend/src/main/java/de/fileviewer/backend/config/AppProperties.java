package de.fileviewer.backend.config;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app")
public record AppProperties(
        Cors cors,
        boolean seedDemoData,
        Storage storage
) {
    public record Cors(List<String> allowedOrigins) {
    }

    public record Storage(
            String provider,
            int streamBufferSize,
            String localDirectory,
            S3 s3
    ) {
        public int effectiveBufferSize() {
            return streamBufferSize > 0 ? streamBufferSize : 65_536;
        }
    }

    public record S3(
            String endpoint,
            String region,
            String accessKey,
            String secretKey,
            String bucket,
            boolean pathStyleAccess
    ) {
    }
}
