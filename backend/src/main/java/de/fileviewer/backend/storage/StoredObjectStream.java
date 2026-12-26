package de.fileviewer.backend.storage;

import java.io.InputStream;

public record StoredObjectStream(
        InputStream inputStream,
        long contentLength,
        String contentType,
        String eTag
) {
}
