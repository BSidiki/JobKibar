package bf.jobkibar.candidacy.infrastructure;

import bf.jobkibar.candidacy.domain.Candidacy;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CandidacyRepository extends JpaRepository<Candidacy, UUID> {

    List<Candidacy> findByUserIdOrderByUpdatedAtDescIdAsc(UUID userId);

    Optional<Candidacy> findByUserIdAndNoticeId(UUID userId, UUID noticeId);

    long countByUserId(UUID userId);

    void deleteByUserIdAndNoticeId(UUID userId, UUID noticeId);
}
