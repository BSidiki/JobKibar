package bf.jobkibar.recruitment.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** Avis gardé par un candidat. Lecture seule : l'ajout et le retrait passent par des requêtes. */
@Entity
@Table(name = "favorite_notice")
public class FavoriteNotice {

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "notice_id", nullable = false, updatable = false)
    private RecruitmentNotice notice;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected FavoriteNotice() {
    }

    public RecruitmentNotice getNotice() {
        return notice;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
