package bf.jobkibar.notification.application;

import bf.jobkibar.recruitment.application.PublicNoticeSummary;
import bf.jobkibar.reference.application.PublicOrganizationResponse;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

/**
 * Notification d'un candidat. Seules les valeurs utiles à son type sont présentes.
 *
 * @param at           moment de l'événement
 * @param unseen       vrai s'il est postérieur à la dernière ouverture des notifications
 * @param notice       avis concerné
 * @param count        nombre d'avis réunis par {@link Type#NOUVELLES_OFFRES}
 * @param search       recherche enregistrée à laquelle ils répondent, ou nul s'ils viennent d'un organisme suivi
 * @param organization organisme suivi qui les a publiés, ou nul s'ils répondent à une recherche
 * @param premiumUntil fin de l'abonnement
 * @param application  candidature suivie, pour un rappel qui la concerne
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record CandidateNotification(Type type, Instant at, boolean unseen, PublicNoticeSummary notice, Integer count,
        SavedSearchResponse search, PublicOrganizationResponse organization, Instant premiumUntil,
        Application application) {

    /** Assez pour écrire un rappel et ouvrir le suivi, même quand l'avis n'est plus public. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Application(UUID noticeId, String title, String organizationName, LocalDate deadline,
            LocalDate interviewOn, @JsonFormat(pattern = "HH:mm") LocalTime interviewTime) {
    }

    public enum Type {
        NOUVELLE_OFFRE,
        /** Plusieurs avis parus le même jour pour la même recherche ou le même organisme. */
        NOUVELLES_OFFRES,
        /** Un avis favori se termine dans trois jours au plus. */
        DATE_LIMITE,
        /** Une candidature suivie n'est pas envoyée, et l'avis se termine dans trois jours au plus. */
        CANDIDATURE_A_ENVOYER,
        /** Un entretien noté dans le suivi a lieu dans trois jours au plus. */
        ENTRETIEN_PROCHE,
        /** Un avis favori a été corrigé, puis publié de nouveau. */
        OFFRE_CORRIGEE,
        /** Même chose, et ses documents ont changé. */
        DOSSIER_MODIFIE,
        PREMIUM_ACTIF,
        PREMIUM_BIENTOT_FINI,
        PREMIUM_FINI,
        /** Un dépôt déclaré n'a pas été retrouvé. Le motif se lit sur le site. */
        DEPOT_REFUSE,
        ADRESSE_A_VERIFIER
    }
}
