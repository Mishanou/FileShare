package ru.novokshon.FileShare.sharing;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;
import ru.novokshon.FileShare.files.StoredFile;
import ru.novokshon.FileShare.users.User;

import java.time.Instant;
import java.util.UUID;

/** Отзываемый токен для скачивания. Для ссылки можно указать получателя и срок действия. */
@Entity
@Table(name = "share_links", indexes = {
        @Index(name = "ix_share_links_file", columnList = "file_id"),
        @Index(name = "ix_share_links_recipient", columnList = "recipient_id")
})
public class ShareLink {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID token;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "file_id", nullable = false, updatable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private StoredFile file;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "recipient_id", updatable = false)
    private User recipient;

    @Column(updatable = false)
    private Instant expiresAt;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private boolean revoked;

    @Column(nullable = false)
    private long downloadCount;

    /** Создаёт пустую сущность для JPA. */
    protected ShareLink() {
    }

    ShareLink(StoredFile file, User recipient, Instant expiresAt, Instant createdAt) {
        this.file = file;
        this.recipient = recipient;
        this.expiresAt = expiresAt;
        this.createdAt = createdAt;
    }

    UUID getToken() {
        return token;
    }

    StoredFile getFile() {
        return file;
    }

    User getRecipient() {
        return recipient;
    }

    Instant getExpiresAt() {
        return expiresAt;
    }

    boolean isRevoked() {
        return revoked;
    }

    long getDownloadCount() {
        return downloadCount;
    }

    boolean isExpired(Instant now) {
        return expiresAt != null && !expiresAt.isAfter(now);
    }

    void revoke() {
        revoked = true;
    }

    void recordDownload() {
        downloadCount++;
    }
}
