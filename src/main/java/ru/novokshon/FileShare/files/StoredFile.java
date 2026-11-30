package ru.novokshon.FileShare.files;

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
import ru.novokshon.FileShare.users.User;

import java.time.Instant;
import java.util.UUID;

/** Метаданные файла, который хранится на диске под своим UUID. */
@Entity
@Table(name = "stored_files", indexes = @Index(name = "ix_stored_files_owner", columnList = "owner_id"))
public class StoredFile {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, length = 255)
    private String originalName;

    @Column(nullable = false)
    private long sizeBytes;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id", nullable = false, updatable = false)
    private User owner;

    /** Создаёт пустую сущность для JPA. */
    protected StoredFile() {
    }

    StoredFile(String originalName, long sizeBytes, User owner) {
        this.originalName = originalName;
        this.sizeBytes = sizeBytes;
        this.owner = owner;
        this.createdAt = Instant.now();
    }

    /** {@return UUID файла, который также служит его именем на диске} */
    public UUID getId() {
        return id;
    }

    /** {@return имя файла, отображаемое пользователю} */
    public String getOriginalName() {
        return originalName;
    }

    /** {@return размер файла в байтах} */
    public long getSizeBytes() {
        return sizeBytes;
    }

    /** {@return время загрузки файла} */
    public Instant getCreatedAt() {
        return createdAt;
    }

    /** {@return учётную запись пользователя, который загрузил файл} */
    public User getOwner() {
        return owner;
    }
}
