package ru.novokshon.FileShare.sharing;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface ShareLinkRepository extends JpaRepository<ShareLink, UUID> {
    @EntityGraph(attributePaths = "recipient")
    List<ShareLink> findAllByFileIdOrderByCreatedAtDesc(UUID fileId);

    Optional<ShareLink> findByTokenAndFileId(UUID token, UUID fileId);

    @Query("select link.file.id from ShareLink link where link.token = :token")
    Optional<UUID> findFileIdByToken(UUID token);

    @EntityGraph(attributePaths = {"file", "file.owner"})
    @Query("""
            select link from ShareLink link
            where link.recipient.username = :username and link.revoked = false
                and (link.expiresAt is null or link.expiresAt > :now)
            order by link.createdAt desc
            """)
    List<ShareLink> findAvailableTo(String username, Instant now);
}
