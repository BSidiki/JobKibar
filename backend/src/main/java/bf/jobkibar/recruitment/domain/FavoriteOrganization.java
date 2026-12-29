package bf.jobkibar.recruitment.domain;

import bf.jobkibar.reference.domain.Organization;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** Organisme suivi par un candidat. Lecture seule : l'ajout et le retrait passent par des requêtes. */
@Entity
@Table(name = "favorite_organization")
public class FavoriteOrganization {

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organization_id", nullable = false, updatable = false)
    private Organization organization;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected FavoriteOrganization() {
    }

    public Organization getOrganization() {
        return organization;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
