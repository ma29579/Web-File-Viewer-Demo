package de.fileviewer.backend.storage;

import java.io.InputStream;
import java.util.Optional;

public interface ObjectStoragePort {

    void ensureBucketExists();

    void putObject(String objectKey, String contentType, long sizeBytes, InputStream inputStream);

    StoredObjectStream openStream(String objectKey, Optional<ByteRange> byteRange);

    Optional<StoredObjectStream> openIfPresent(String objectKey);

    boolean exists(String objectKey);

    void deleteObject(String objectKey);
}
