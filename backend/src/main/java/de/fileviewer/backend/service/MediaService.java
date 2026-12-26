package de.fileviewer.backend.service;

import de.fileviewer.backend.config.AppProperties;
import de.fileviewer.backend.domain.MediaObject;
import de.fileviewer.backend.domain.MediaType;
import de.fileviewer.backend.repository.CommentRepository;
import de.fileviewer.backend.repository.MediaObjectRepository;
import de.fileviewer.backend.storage.ByteRange;
import de.fileviewer.backend.storage.ObjectStoragePort;
import de.fileviewer.backend.storage.StoredObjectStream;
import de.fileviewer.backend.web.dto.MediaObjectDto;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

@Service
public class MediaService {

    private final MediaObjectRepository mediaObjectRepository;
    private final CommentRepository commentRepository;
    private final ObjectStoragePort objectStoragePort;
    private final int streamBufferSize;

    public MediaService(
            MediaObjectRepository mediaObjectRepository,
            CommentRepository commentRepository,
            ObjectStoragePort objectStoragePort,
            AppProperties appProperties
    ) {
        this.mediaObjectRepository = mediaObjectRepository;
        this.commentRepository = commentRepository;
        this.objectStoragePort = objectStoragePort;
        this.streamBufferSize = appProperties.storage().effectiveBufferSize();
    }

    @Transactional(readOnly = true)
    public List<MediaObjectDto> listMedia(Optional<MediaType> filterType) {
        List<MediaObject> entities = filterType
                .map(mediaObjectRepository::findByMediaTypeOrderByCreatedAtAsc)
                .orElseGet(mediaObjectRepository::findAllByOrderByCreatedAtAsc);

        return entities.stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public MediaObjectDto getMediaMetadata(UUID id) {
        return toDto(findEntityOrThrow(id));
    }

    @Transactional(readOnly = true)
    public MediaObject findEntityOrThrow(UUID id) {
        return mediaObjectRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Medienobjekt mit ID '" + id + "' wurde nicht gefunden."));
    }

    /**
     * Bereitet einen speicherschonenden Streaming-Transfer aus dem Object Storage vor.
     * Nutzt einen konstanten Puffer (Standard: 64 KB), sodass auch sehr große Dateien den JVM-Heap nicht belasten.
     */
    @Transactional(readOnly = true)
    public StreamPrepared prepareStream(UUID id, String rangeHeader) {
        MediaObject media = findEntityOrThrow(id);
        Optional<ByteRange> parsedRange = ByteRange.parse(rangeHeader, media.getSizeBytes());
        StoredObjectStream storedStream = objectStoragePort.openStream(media.getObjectKey(), parsedRange);

        long responseLength = parsedRange
                .map(ByteRange::contentLength)
                .orElse(media.getSizeBytes());

        StreamingResponseBody body = outputStream -> {
            byte[] buffer = new byte[streamBufferSize];
            try (InputStream in = storedStream.inputStream()) {
                long remaining = responseLength;
                int bytesRead;
                while (remaining > 0 && (bytesRead = in.read(buffer, 0, (int) Math.min(buffer.length, remaining))) != -1) {
                    outputStream.write(buffer, 0, bytesRead);
                    remaining -= bytesRead;
                }
                outputStream.flush();
            }
        };

        return new StreamPrepared(
                media,
                parsedRange,
                responseLength,
                storedStream.eTag(),
                body
        );
    }

    @Transactional
    public MediaObjectDto uploadMedia(String title, String description, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new UnsupportedMediaFormatException("Es wurde keine gültige Datei übermittelt.");
        }

        String originalName = Optional.ofNullable(file.getOriginalFilename())
                .filter(name -> !name.isBlank())
                .orElse("upload.bin");
        String lowerName = originalName.toLowerCase(Locale.ROOT);
        String rawContentType = Optional.ofNullable(file.getContentType()).orElse("").toLowerCase(Locale.ROOT);

        MediaType mediaType;
        String normalizedContentType;
        if (rawContentType.equals("application/pdf") || lowerName.endsWith(".pdf")) {
            mediaType = MediaType.DOCUMENT;
            normalizedContentType = "application/pdf";
        } else if (rawContentType.equals("video/mp4") || lowerName.endsWith(".mp4")) {
            mediaType = MediaType.VIDEO;
            normalizedContentType = "video/mp4";
        } else {
            throw new UnsupportedMediaFormatException(
                    "Nur PDF-Dokumente (application/pdf) und MP4-Videos (video/mp4) werden unterstützt."
            );
        }

        UUID id = UUID.randomUUID();
        String sanitizedFileName = originalName.replaceAll("[^a-zA-Z0-9._-]", "_");
        String objectKey = mediaType.name().toLowerCase(Locale.ROOT) + "s/" + id + "/" + sanitizedFileName;

        Integer pageCount = null;
        Path tempPdf = null;
        try {
            objectStoragePort.ensureBucketExists();
            if (mediaType == MediaType.DOCUMENT) {
                tempPdf = Files.createTempFile("upload-pdf-", ".pdf");
                try (InputStream in = file.getInputStream()) {
                    Files.copy(in, tempPdf, StandardCopyOption.REPLACE_EXISTING);
                }
                try (PDDocument doc = Loader.loadPDF(tempPdf.toFile())) {
                    pageCount = doc.getNumberOfPages();
                } catch (IOException ignored) {
                    pageCount = null;
                }
                long actualSize = Files.size(tempPdf);
                try (InputStream storageIn = Files.newInputStream(tempPdf)) {
                    objectStoragePort.putObject(objectKey, normalizedContentType, actualSize, storageIn);
                }
            } else {
                try (InputStream in = file.getInputStream()) {
                    objectStoragePort.putObject(objectKey, normalizedContentType, file.getSize(), in);
                }
            }
        } catch (IOException ex) {
            throw new UncheckedIOException("Fehler beim Streamen der hochgeladenen Datei in den Object Storage.", ex);
        } finally {
            if (tempPdf != null) {
                try {
                    Files.deleteIfExists(tempPdf);
                } catch (IOException ignored) {
                }
            }
        }

        String effectiveTitle = (title != null && !title.isBlank()) ? title.trim() : originalName;
        String effectiveDesc = (description != null && !description.isBlank()) ? description.trim() : null;

        MediaObject saved = mediaObjectRepository.save(new MediaObject(
                id,
                effectiveTitle,
                effectiveDesc,
                mediaType,
                normalizedContentType,
                originalName,
                objectKey,
                file.getSize(),
                pageCount,
                null,
                Instant.now()
        ));

        return toDto(saved);
    }

    private MediaObjectDto toDto(MediaObject entity) {
        long commentCount = commentRepository.countByMediaObjectId(entity.getId());
        return new MediaObjectDto(
                entity.getId(),
                entity.getTitle(),
                entity.getDescription(),
                entity.getMediaType(),
                entity.getContentType(),
                entity.getFileName(),
                entity.getSizeBytes(),
                entity.getPageCount(),
                entity.getDurationSeconds(),
                commentCount,
                "/api/v1/media/" + entity.getId() + "/stream",
                entity.getCreatedAt()
        );
    }

    public record StreamPrepared(
            MediaObject mediaObject,
            Optional<ByteRange> byteRange,
            long contentLength,
            String eTag,
            StreamingResponseBody body
    ) {
    }
}
