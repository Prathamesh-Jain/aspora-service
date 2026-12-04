package com.orders.entity;

import com.orders.entity.enums.UserStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Objects;

/**
 * JPA entity for one row of the MySQL table {@code users}
 * (schema: {@code src/main/resources/db/migration.sql}). {@code id} is the user id.
 */
@Getter
@Setter
@Entity
@Table(name = UserEntity.TABLE_NAME)
public class UserEntity {

    public static final String TABLE_NAME = "users";

    /** Column names. */
    public static final String COLUMN_ID = "id";
    public static final String COLUMN_NAME = "name";
    public static final String COLUMN_EMAIL = "email";
    public static final String COLUMN_PHONE = "phone";
    public static final String COLUMN_STATUS = "status";
    public static final String COLUMN_CREATED_AT = "created_at";
    public static final String COLUMN_UPDATED_AT = "updated_at";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = COLUMN_ID, nullable = false, updatable = false)
    private Long id;

    @Column(name = COLUMN_NAME, nullable = false, length = 100)
    private String name;

    @Column(name = COLUMN_EMAIL, nullable = false, unique = true)
    private String email;

    @Column(name = COLUMN_PHONE, unique = true, length = 20)
    private String phone;

    @Enumerated(EnumType.STRING)
    @Column(name = COLUMN_STATUS, nullable = false, length = 20)
    private UserStatus status = UserStatus.ACTIVE;

    /** Set on insert, in UTC. */
    @Column(name = COLUMN_CREATED_AT, nullable = false, updatable = false)
    private LocalDateTime createdAt;

    /** Set on insert and every update, in UTC. */
    @Column(name = COLUMN_UPDATED_AT, nullable = false)
    private LocalDateTime updatedAt;

    public UserEntity() {
    }

    public UserEntity(String name, String email, String phone) {
        this.name = name;
        this.email = email;
        this.phone = phone;
    }

    @PrePersist
    void onCreate() {
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = LocalDateTime.now(ZoneOffset.UTC);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof UserEntity that)) {
            return false;
        }
        return id != null && Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }

    /** Leaves out email/phone so personal data doesn't end up in logs. */
    @Override
    public String toString() {
        return "UserEntity{id=" + id + ", status=" + status + "}";
    }
}
