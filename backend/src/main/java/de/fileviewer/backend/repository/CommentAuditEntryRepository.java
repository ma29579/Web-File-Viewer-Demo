package de.fileviewer.backend.repository;

import de.fileviewer.backend.domain.CommentAuditEntry;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CommentAuditEntryRepository extends JpaRepository<CommentAuditEntry, UUID> {

    List<CommentAuditEntry> findByMediaObjectIdOrderByOccurredAtDesc(UUID mediaObjectId);

    List<CommentAuditEntry> findByMediaObjectIdAndCommentIdOrderByOccurredAtAsc(UUID mediaObjectId, UUID commentId);
}
