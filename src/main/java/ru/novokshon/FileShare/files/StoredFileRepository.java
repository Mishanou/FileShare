package ru.novokshon.FileShare.files;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface StoredFileRepository extends JpaRepository<StoredFile, UUID> {
    @EntityGraph(attributePaths = "owner")
    List<StoredFile> findAllByOwnerUsernameOrderByCreatedAtDesc(String username);

    @EntityGraph(attributePaths = "owner")
    List<StoredFile> findAllByOrderByCreatedAtDesc();

    @Query("select f from StoredFile f where f.id = :id")
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<StoredFile> findForUpdate(UUID id);
}
