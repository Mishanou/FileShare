package ru.novokshon.FileShare.sharing;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Выполняет запросы для управления ссылками и получения списка файлов, доступных получателю. */
interface ShareLinkRepository extends JpaRepository<ShareLink, UUID> {
    /**
     * Возвращает ссылки на файл, включая просроченные и отозванные.
     * @param fileId UUID файла
     * @return ссылки от новых к старым, со сведениями о получателях
     */
    @EntityGraph(attributePaths = "recipient")
    List<ShareLink> findAllByFileIdOrderByCreatedAtDesc(UUID fileId);

    /**
     * Ищет токен среди ссылок на указанный файл.
     * @param token токен ссылки
     * @param fileId UUID файла
     * @return ссылку, если она принадлежит указанному файлу
     */
    Optional<ShareLink> findByTokenAndFileId(UUID token, UUID fileId);

    /**
     * Определяет UUID файла без загрузки сущности ссылки.
     * @param token токен ссылки
     * @return UUID файла, на который ведёт ссылка, если токен существует
     */
    @Query("select link.file.id from ShareLink link where link.token = :token")
    Optional<UUID> findFileIdByToken(UUID token);

    /**
     * Выгружает активные персональные ссылки, назначенные пользователю.
     * @param username логин получателя
     * @param now момент времени для проверки срока действия
     * @return доступные ссылки с метаданными файлов и сведениями о владельцах
     */
    @EntityGraph(attributePaths = {"file", "file.owner"})
    @Query("""
            select link from ShareLink link
            where link.recipient.username = :username and link.revoked = false
                and (link.expiresAt is null or link.expiresAt > :now)
            order by link.createdAt desc
            """)
    List<ShareLink> findAvailableTo(String username, Instant now);

    /**
     * Удаляет персональные ссылки, назначенные удаляемому пользователю.
     * @param recipientId идентификатор получателя
     */
    @Modifying(flushAutomatically = true)
    @Query("delete from ShareLink link where link.recipient.id = :recipientId")
    void deleteForRecipient(long recipientId);
}
