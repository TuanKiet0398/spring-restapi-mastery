package com.spring.springrestwithai.feature.auth;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

    Optional<RefreshToken> findByToken(String tokenHash);

    /**
     * Atomically revokes the token only if it is still usable. Returns 1 for exactly one caller even when
     * several requests present the same token concurrently; the others get 0.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE RefreshToken t SET t.revoked = true "
            + "WHERE t.token = :tokenHash AND t.revoked = false AND t.expiresAt > :now")
    int revokeIfUsable(@Param("tokenHash") String tokenHash, @Param("now") Instant now);

    @Modifying
    @Query("UPDATE RefreshToken t SET t.revoked = true "
            + "WHERE t.revoked = false AND t.user.id IN (SELECT u.id FROM User u WHERE u.email = :email)")
    int revokeAllByUserEmail(@Param("email") String email);

    @Modifying
    @Query("DELETE FROM RefreshToken t WHERE t.expiresAt < :now")
    int deleteExpired(@Param("now") Instant now);
}
