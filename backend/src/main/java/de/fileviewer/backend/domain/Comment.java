package de.fileviewer.backend.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "comments")
public class Comment {

    @Id
    @Column(nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "media_object_id", nullable = false, updatable = false)
    private MediaObject mediaObject;

    @Column(nullable = false, length = 120)
    private String author;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;

    @Column(name = "page_number")
    private Integer pageNumber;

    @Column(name = "video_timestamp_seconds")
    private Integer videoTimestampSeconds;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Comment() {
    }

    public Comment(
            UUID id,
            MediaObject mediaObject,
            String author,
            String content,
            Integer pageNumber,
            Integer videoTimestampSeconds,
            Instant createdAt
    ) {
        this.id = id;
        this.mediaObject = mediaObject;
        this.author = author;
        this.content = content;
        this.pageNumber = pageNumber;
        this.videoTimestampSeconds = videoTimestampSeconds;
        this.createdAt = createdAt;
        this.updatedAt = createdAt;
    }

    public void updateContent(String newContent, Instant updatedAt) {
        this.content = newContent;
        this.updatedAt = updatedAt;
    }

    public UUID getId() {
        return id;
    }

    public MediaObject getMediaObject() {
        return mediaObject;
    }

    public String getAuthor() {
        return author;
    }

    public String getContent() {
        return content;
    }

    public Integer getPageNumber() {
        return pageNumber;
    }

    public Integer getVideoTimestampSeconds() {
        return videoTimestampSeconds;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
