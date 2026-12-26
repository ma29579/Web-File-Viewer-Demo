package de.fileviewer.backend.service;

import de.fileviewer.backend.domain.AuditAction;
import de.fileviewer.backend.domain.Comment;
import de.fileviewer.backend.domain.CommentAuditEntry;
import de.fileviewer.backend.domain.MediaObject;
import de.fileviewer.backend.repository.CommentAuditEntryRepository;
import de.fileviewer.backend.repository.CommentRepository;
import de.fileviewer.backend.web.dto.CommentAuditEntryDto;
import de.fileviewer.backend.web.dto.CommentDto;
import de.fileviewer.backend.web.dto.CreateCommentRequest;
import de.fileviewer.backend.web.dto.UpdateCommentRequest;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CommentService {

    private final CommentRepository commentRepository;
    private final CommentAuditEntryRepository auditRepository;
    private final MediaService mediaService;

    public CommentService(
            CommentRepository commentRepository,
            CommentAuditEntryRepository auditRepository,
            MediaService mediaService
    ) {
        this.commentRepository = commentRepository;
        this.auditRepository = auditRepository;
        this.mediaService = mediaService;
    }

    @Transactional(readOnly = true)
    public List<CommentDto> listComments(UUID mediaObjectId) {
        mediaService.findEntityOrThrow(mediaObjectId);
        return commentRepository.findByMediaObjectIdOrderByCreatedAtAsc(mediaObjectId)
                .stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional
    public CommentDto createComment(UUID mediaObjectId, CreateCommentRequest request) {
        MediaObject media = mediaService.findEntityOrThrow(mediaObjectId);
        Instant now = Instant.now();
        UUID commentId = UUID.randomUUID();
        String author = request.author().trim();
        String content = request.content().trim();

        Comment comment = commentRepository.save(new Comment(
                commentId,
                media,
                author,
                content,
                request.pageNumber(),
                request.videoTimestampSeconds(),
                now
        ));

        auditRepository.save(new CommentAuditEntry(
                UUID.randomUUID(),
                commentId,
                mediaObjectId,
                AuditAction.CREATED,
                author,
                null,
                content,
                now
        ));

        return toDto(comment);
    }

    @Transactional
    public CommentDto updateComment(UUID mediaObjectId, UUID commentId, UpdateCommentRequest request) {
        mediaService.findEntityOrThrow(mediaObjectId);
        Comment comment = commentRepository.findByIdAndMediaObjectId(commentId, mediaObjectId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Kommentar '" + commentId + "' für Objekt '" + mediaObjectId + "' wurde nicht gefunden."
                ));

        String previousContent = comment.getContent();
        String newContent = request.content().trim();
        String actor = request.actor().trim();
        Instant now = Instant.now();
        if (!now.isAfter(comment.getCreatedAt())) {
            now = comment.getCreatedAt().plusMillis(1);
        }

        comment.updateContent(newContent, now);
        Comment saved = commentRepository.save(comment);

        auditRepository.save(new CommentAuditEntry(
                UUID.randomUUID(),
                commentId,
                mediaObjectId,
                AuditAction.UPDATED,
                actor,
                previousContent,
                newContent,
                now
        ));

        return toDto(saved);
    }

    @Transactional
    public void deleteComment(UUID mediaObjectId, UUID commentId, String actor) {
        mediaService.findEntityOrThrow(mediaObjectId);
        Comment comment = commentRepository.findByIdAndMediaObjectId(commentId, mediaObjectId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Kommentar '" + commentId + "' für Objekt '" + mediaObjectId + "' wurde nicht gefunden."
                ));

        String effectiveActor = (actor != null && !actor.isBlank()) ? actor.trim() : "Unbekannte:r Nutzer:in";
        String previousContent = comment.getContent();
        Instant now = Instant.now();

        commentRepository.delete(comment);

        auditRepository.save(new CommentAuditEntry(
                UUID.randomUUID(),
                commentId,
                mediaObjectId,
                AuditAction.DELETED,
                effectiveActor,
                previousContent,
                null,
                now
        ));
    }

    @Transactional(readOnly = true)
    public List<CommentAuditEntryDto> listAuditForMedia(UUID mediaObjectId) {
        mediaService.findEntityOrThrow(mediaObjectId);
        return auditRepository.findByMediaObjectIdOrderByOccurredAtDesc(mediaObjectId)
                .stream()
                .map(this::toAuditDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<CommentAuditEntryDto> listAuditForComment(UUID mediaObjectId, UUID commentId) {
        mediaService.findEntityOrThrow(mediaObjectId);
        return auditRepository.findByMediaObjectIdAndCommentIdOrderByOccurredAtAsc(mediaObjectId, commentId)
                .stream()
                .map(this::toAuditDto)
                .toList();
    }

    private CommentDto toDto(Comment entity) {
        return new CommentDto(
                entity.getId(),
                entity.getMediaObject().getId(),
                entity.getAuthor(),
                entity.getContent(),
                entity.getPageNumber(),
                entity.getVideoTimestampSeconds(),
                entity.getCreatedAt(),
                entity.getUpdatedAt(),
                entity.getUpdatedAt().isAfter(entity.getCreatedAt())
        );
    }

    private CommentAuditEntryDto toAuditDto(CommentAuditEntry entry) {
        return new CommentAuditEntryDto(
                entry.getId(),
                entry.getCommentId(),
                entry.getMediaObjectId(),
                entry.getAction(),
                entry.getActor(),
                entry.getPreviousContent(),
                entry.getNewContent(),
                entry.getOccurredAt()
        );
    }
}
