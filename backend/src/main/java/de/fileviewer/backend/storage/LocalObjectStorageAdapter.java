package de.fileviewer.backend.storage;

import de.fileviewer.backend.config.AppProperties;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.channels.Channels;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.Optional;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.storage.provider", havingValue = "local")
public class LocalObjectStorageAdapter implements ObjectStoragePort {

    private final Path rootDir;

    public LocalObjectStorageAdapter(AppProperties appProperties) {
        String configured = appProperties.storage().localDirectory();
        this.rootDir = Path.of(configured != null ? configured : "./.local-data/object-storage")
                .toAbsolutePath()
                .normalize();
    }

    @Override
    public void ensureBucketExists() {
        try {
            Files.createDirectories(rootDir);
        } catch (IOException ex) {
            throw new UncheckedIOException("Lokales Object-Storage-Verzeichnis konnte nicht angelegt werden.", ex);
        }
    }

    @Override
    public void putObject(String objectKey, String contentType, long sizeBytes, InputStream inputStream) {
        ensureBucketExists();
        Path target = resolveSafePath(objectKey);
        try {
            Files.createDirectories(target.getParent());
            Path staged = Files.createTempFile(target.getParent(), "upload-", ".part");
            try {
                Files.copy(inputStream, staged, StandardCopyOption.REPLACE_EXISTING);
                Files.move(staged, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } finally {
                Files.deleteIfExists(staged);
            }
        } catch (IOException ex) {
            throw new UncheckedIOException("Objekt konnte nicht gespeichert werden: " + objectKey, ex);
        }
    }

    @Override
    public StoredObjectStream openStream(String objectKey, Optional<ByteRange> byteRange) {
        Path target = resolveSafePath(objectKey);
        try {
            long fileSize = Files.size(target);
            FileChannel channel = FileChannel.open(target, StandardOpenOption.READ);
            if (byteRange.isPresent()) {
                ByteRange range = byteRange.get();
                channel.position(range.start());
                InputStream bounded = new BoundedChannelInputStream(Channels.newInputStream(channel), range.contentLength());
                return new StoredObjectStream(bounded, range.contentLength(), null, "\"" + fileSize + "\"");
            }
            return new StoredObjectStream(Channels.newInputStream(channel), fileSize, null, "\"" + fileSize + "\"");
        } catch (IOException ex) {
            throw new UncheckedIOException("Objekt-Stream konnte nicht geöffnet werden: " + objectKey, ex);
        }
    }

    @Override
    public Optional<StoredObjectStream> openIfPresent(String objectKey) {
        if (Files.notExists(resolveSafePath(objectKey))) return Optional.empty();
        return Optional.of(openStream(objectKey, Optional.empty()));
    }

    @Override
    public boolean exists(String objectKey) {
        return Files.isRegularFile(resolveSafePath(objectKey));
    }

    @Override
    public void deleteObject(String objectKey) {
        Path target = resolveSafePath(objectKey);
        try {
            Files.deleteIfExists(target);
        } catch (IOException ex) {
            throw new UncheckedIOException("Objekt konnte nicht gelöscht werden: " + objectKey, ex);
        }
    }

    private Path resolveSafePath(String objectKey) {
        Path resolved = rootDir.resolve(objectKey).normalize();
        if (!resolved.startsWith(rootDir)) {
            throw new IllegalArgumentException("Ungültiger Object-Key: " + objectKey);
        }
        return resolved;
    }

    private static final class BoundedChannelInputStream extends FilterInputStream {
        private long remaining;

        private BoundedChannelInputStream(InputStream in, long maxBytes) {
            super(in);
            this.remaining = maxBytes;
        }

        @Override
        public int read() throws IOException {
            if (remaining <= 0) {
                return -1;
            }
            int result = super.read();
            if (result != -1) {
                remaining--;
            }
            return result;
        }

        @Override
        public int read(byte[] b, int off, int len) throws IOException {
            if (remaining <= 0) {
                return -1;
            }
            int toRead = (int) Math.min(len, remaining);
            int count = super.read(b, off, toRead);
            if (count > 0) {
                remaining -= count;
            }
            return count;
        }
    }
}
