package io.github.akarshanreal.shawty.repositories;

import io.github.akarshanreal.shawty.models.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByUsername(String username);

    Optional<User> findByEmail(String email);

    boolean existsByUsername(String username);

    boolean existsByEmail(String email);

    @Query("""
            SELECT u FROM User u
            WHERE u.onboardingNudgeSentAt IS NULL
              AND u.createdAt <= :cutoff
              AND NOT EXISTS (SELECT 1 FROM Link l WHERE l.user = u)
            """)
    List<User> findUsersEligibleForOnboardingNudge(@Param("cutoff") Instant cutoff);
}
