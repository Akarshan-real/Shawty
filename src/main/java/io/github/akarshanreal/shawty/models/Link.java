package io.github.akarshanreal.shawty.models;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

import java.time.Instant;

@Entity
@Table(
        name = "links",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_links_long_url", columnNames = "long_url"),
                @UniqueConstraint(name = "uk_links_short_url", columnNames = "short_url")
        },
        indexes = {
                @Index(name = "idx_links_user_id", columnList = "user_id")
        }
)
@Builder
@Getter
@Setter
@ToString(exclude = "user")
@NoArgsConstructor
@AllArgsConstructor
public class Link {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    @NotBlank
    @Size(min = 4, max = 2000, message = "URL must be in between 4 and 2000 characters.")
    @Column(name = "long_url", nullable = false, length = 2000)
    private String longUrl;

    @NotBlank
    @Column(name = "short_url", nullable = false, length = 64)
    private String shortUrl;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "expires_at")
    private Instant expiresAt;

    @Column(name = "expiry_notified_at")
    private Instant expiryNotifiedAt;

    @PrePersist
    void prePersist() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }
}
