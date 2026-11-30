package ru.novokshon.FileShare.users;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;

/** Учётная запись FileShare и данные для аутентификации. */
@Entity
@Table(name = "users", uniqueConstraints = @UniqueConstraint(name = User.USERNAME_CONSTRAINT, columnNames = "username"))
public class User {
    /** Ограничение базы данных, обеспечивающее уникальность логинов. */
    static final String USERNAME_CONSTRAINT = "uk_users_username";

    /** Максимальная длина логина для проверки и хранения в базе. */
    static final int USERNAME_MAX_LENGTH = 100;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = USERNAME_MAX_LENGTH)
    private String username;

    @Column(nullable = false, length = 60)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private Role role;

    @Column(nullable = false)
    private boolean enabled;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    /** Создаёт пустую сущность для JPA. */
    protected User() {
    }

    User(String username, String passwordHash, Role role) {
        this.username = username;
        this.passwordHash = passwordHash;
        this.role = role;
        this.enabled = true;
        this.createdAt = Instant.now();
    }

    /** {@return идентификатор учётной записи в базе данных} */
    public Long getId() {
        return id;
    }

    /** {@return уникальный логин учётной записи} */
    public String getUsername() {
        return username;
    }

    /** {@return хеш BCrypt для проверки пароля} */
    public String getPasswordHash() {
        return passwordHash;
    }

    /** {@return роль учётной записи} */
    public Role getRole() {
        return role;
    }

    /** {@return может ли пользователь войти и работать в приложении} */
    public boolean isEnabled() {
        return enabled;
    }

    void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    /** {@return время создания учётной записи} */
    public Instant getCreatedAt() {
        return createdAt;
    }
}
