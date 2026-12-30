package bf.jobkibar.candidacy.domain;

import bf.jobkibar.common.audit.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Candidature suivie par un candidat, avec la date de chaque étape franchie. */
@Entity
@Table(name = "candidacy")
public class Candidacy extends AuditableEntity {

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Column(name = "notice_id", nullable = false, updatable = false)
    private UUID noticeId;

    /** Titre de l'avis au début du suivi. */
    @Column(nullable = false, updatable = false)
    private String title;

    @Column(name = "organization_name", nullable = false, updatable = false)
    private String organizationName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private CandidacyStatus status;

    @Column(name = "sent_on")
    private LocalDate sentOn;

    @Column(name = "interview_on")
    private LocalDate interviewOn;

    @Column(name = "interview_time")
    private LocalTime interviewTime;

    /** Adresse, numéro de téléphone ou lien vidéo. */
    @Column(name = "interview_place")
    private String interviewPlace;

    @Column(name = "answered_on")
    private LocalDate answeredOn;

    private String note;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false)
    private List<CandidacyReply> replies = List.of();

    protected Candidacy() {
    }

    public Candidacy(UUID userId, UUID noticeId, String title, String organizationName) {
        this.userId = userId;
        this.noticeId = noticeId;
        this.title = title;
        this.organizationName = organizationName;
    }

    /** Les étapes précédentes gardent leur date. Revenir en arrière efface celles qui suivent. */
    public void moveTo(CandidacyStatus status, LocalDate date) {
        this.status = status;
        switch (status) {
            case A_ENVOYER -> {
                sentOn = null;
                clearInterview();
                answeredOn = null;
            }
            case ENVOYEE -> {
                sentOn = date;
                clearInterview();
                answeredOn = null;
            }
            case ENTRETIEN -> {
                interviewOn = date;
                answeredOn = null;
            }
            case ACCEPTEE, REFUSEE -> answeredOn = date;
        }
    }

    private void clearInterview() {
        interviewOn = null;
        interviewTime = null;
        interviewPlace = null;
    }

    public void setInterviewDetails(LocalTime time, String place) {
        interviewTime = time;
        interviewPlace = place;
    }

    public void setReplies(List<CandidacyReply> replies) {
        this.replies = replies;
    }

    public void setNote(String note) {
        this.note = note;
    }

    public UUID getNoticeId() {
        return noticeId;
    }

    public String getTitle() {
        return title;
    }

    public String getOrganizationName() {
        return organizationName;
    }

    public CandidacyStatus getStatus() {
        return status;
    }

    public LocalDate getSentOn() {
        return sentOn;
    }

    public LocalDate getInterviewOn() {
        return interviewOn;
    }

    public LocalTime getInterviewTime() {
        return interviewTime;
    }

    public String getInterviewPlace() {
        return interviewPlace;
    }

    public LocalDate getAnsweredOn() {
        return answeredOn;
    }

    public String getNote() {
        return note;
    }

    public List<CandidacyReply> getReplies() {
        return replies;
    }
}
