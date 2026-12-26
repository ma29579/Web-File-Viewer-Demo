package de.fileviewer.backend.repository;

import de.fileviewer.backend.domain.Comment;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CommentRepository extends JpaRepository<Comment, UUID> {

    List<Comment> findByMediaObjectIdOrderByCreatedAtAsc(UUID mediaObjectId);

    Optional<Comment> findByIdAndMediaObjectId(UUID id, UUID mediaObjectId);

    long countByMediaObjectId(UUID mediaObjectId);
}
