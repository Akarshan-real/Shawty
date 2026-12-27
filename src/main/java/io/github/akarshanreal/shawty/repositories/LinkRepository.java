package io.github.akarshanreal.shawty.repositories;

import io.github.akarshanreal.shawty.models.Link;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public interface LinkRepository extends JpaRepository<Link, Long> {

    @EntityGraph(attributePaths = "user")
    Optional<Link> findByLongUrl(String longUrl);

    @EntityGraph(attributePaths = "user")
    Optional<Link> findByShortUrl(String shortUrl);

    boolean existsByLongUrl(String longUrl);

    boolean existsByShortUrl(String shortUrl);

    @EntityGraph(attributePaths = "user")
    List<Link> findByUserIdOrderByCreatedAtDesc(Long userId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE Link l SET l.user = null WHERE l.user.id = :userId")
    int clearOwnerByUserId(@Param("userId") Long userId);

    @EntityGraph(attributePaths = "user")
    @Query("""
            SELECT l FROM Link l
            WHERE l.user IS NOT NULL
              AND l.expiryNotifiedAt IS NULL
              AND l.expiresAt IS NOT NULL
              AND l.expiresAt > :now
              AND l.expiresAt <= :threshold
            """)
    List<Link> findLinksExpiringSoon(@Param("now") Instant now, @Param("threshold") Instant threshold);
}
