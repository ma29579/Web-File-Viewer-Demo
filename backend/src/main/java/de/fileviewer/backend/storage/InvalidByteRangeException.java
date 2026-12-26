package de.fileviewer.backend.storage;

public class InvalidByteRangeException extends RuntimeException {

    private final long totalSizeBytes;

    public InvalidByteRangeException(String message, long totalSizeBytes) {
        super(message);
        this.totalSizeBytes = totalSizeBytes;
    }

    public long getTotalSizeBytes() {
        return totalSizeBytes;
    }
}
