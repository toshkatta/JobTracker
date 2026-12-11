package com.todoratanasov.jobtracker.repository;

import com.todoratanasov.jobtracker.entity.RefreshToken;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, UUID> {

  Optional<RefreshToken> findByTokenHash(String tokenHash);

  /**
   * Revokes the token only if it is not revoked yet. Returns 0 when another request revoked it first.
   * Unlike revokeFamily it does not clear the persistence context: the caller still needs the loaded
   * token's lazy user to issue the next token.
   */
  @Modifying
  @Query("update RefreshToken t set t.revokedAt = :now where t.tokenHash = :tokenHash and t.revokedAt is null")
  int revokeIfNotRevoked(String tokenHash, Instant now);

  @Modifying(clearAutomatically = true)
  @Query("update RefreshToken t set t.revokedAt = :now where t.familyId = :familyId and t.revokedAt is null")
  int revokeFamily(UUID familyId, Instant now);

  /**
   * Deletes whole families, never single tokens: Token Reuse detection needs a used token's row for as long as a newer
   * token of its family can still be used.
   */
  @Modifying(clearAutomatically = true)
  @Query(
    """
        delete from RefreshToken t where t.familyId in (
          select f.familyId from RefreshToken f group by f.familyId having max(f.expiresAt) <= :now
        )"""
  )
  int deleteExpiredFamilies(Instant now);
}
