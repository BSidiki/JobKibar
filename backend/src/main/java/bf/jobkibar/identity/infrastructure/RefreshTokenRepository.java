package bf.jobkibar.identity.infrastructure;

import bf.jobkibar.identity.domain.RefreshToken;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, UUID> {

    /** Verrouille la ligne : un même jeton ne peut pas être échangé deux fois en parallèle. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<RefreshToken> findByTokenHash(String tokenHash);

    @Modifying
    @Query("update RefreshToken t set t.revokedAt = :at where t.familyId = :familyId and t.revokedAt is null")
    void revokeFamily(UUID familyId, Instant at);

    @Modifying
    @Query("delete from RefreshToken t where t.user.id = :userId and t.expiresAt < :before")
    void deleteExpired(UUID userId, Instant before);
}
