package de.fileviewer.backend.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "comment_audit_entries")
public class CommentAuditEntry {

    @Id
    @Column(nullable = false, updatable = false)
    private UUID id;

    @Column(name = "comment_id", nullable = false, updatable = false)
    private UUID commentId;

    @Column(name = "media_object_id", nullable = false, updatable = false)
    private UUID mediaObjectId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 32)
    private AuditAction action;

    @Column(nullable = false, updatable = false, length = 120)
    private String actor;

    @Column(name = "previous_content", updatable = false, columnDefinition = "TEXT")
    private String previousContent;

    @Column(name = "new_content", updatable = false, columnDefinition = "TEXT")
    private String newContent;

    @Column(name = "occurred_at", nullable = false, updatable = false)
    private Instant occurredAt;

    protected CommentAuditEntry() {
    }

    public CommentAuditEntry(
            UUID id,
            UUID commentId,
            UUID mediaObjectId,
            AuditAction action,
            String actor,
            String previousContent,
            String newContent,
            Instant occurredAt
    ) {
        this.id = id;
        this.commentId = commentId;
        this.mediaObjectId = mediaObjectId;
        this.action = action;
        this.actor = actor;
        this.previousContent = previousContent;
        this.newContent = newContent;
        this.occurredAt = occurredAt;
    }

    public UUID getId() {
        return id;
    }

    public UUID getCommentId() {
        return commentId;
    }

    public UUID getMediaObjectId() {
        return mediaObjectId;
    }

    public AuditAction getAction() {
        return action;
    }

    public String getActor() {
        return actor;
    }

    public String getPreviousContent() {
        return previousContent;
    }

    public String getNewContent() {
        return newContent;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }
}
