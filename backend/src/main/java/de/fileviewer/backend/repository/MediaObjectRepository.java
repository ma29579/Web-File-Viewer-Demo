package de.fileviewer.backend.repository;

import de.fileviewer.backend.domain.MediaObject;
import de.fileviewer.backend.domain.MediaType;
import java.util.List;
import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MediaObjectRepository extends JpaRepository<MediaObject, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from MediaObject m where m.id = :id")
    Optional<MediaObject> lockForAnnotationUpdate(UUID id);

    List<MediaObject> findAllByOrderByCreatedAtAsc();

    List<MediaObject> findByMediaTypeOrderByCreatedAtAsc(MediaType mediaType);
}
