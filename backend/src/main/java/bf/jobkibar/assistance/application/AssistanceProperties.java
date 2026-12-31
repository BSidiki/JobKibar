package bf.jobkibar.assistance.application;

import java.math.BigDecimal;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Aide par intelligence artificielle. Une configuration incomplète empêche le démarrage.
 *
 * @param provider        code du prestataire ; vide : l'aide est fermée
 * @param claudeKey       clé d'API d'Anthropic, exigée par le prestataire {@code claude}
 * @param monthlyBudget   dépense totale à ne pas dépasser par mois, en dollars
 * @param lettersPerMonth lettres par abonné et par mois
 * @param cvPerMonth      améliorations de CV par abonné et par mois
 * @param interviewsPerMonth entretiens simulés par abonné et par mois ; chacun donne droit à deux bilans
 */
@ConfigurationProperties("jobkibar.assistance")
public record AssistanceProperties(String provider, String claudeKey, BigDecimal monthlyBudget, int lettersPerMonth,
        int cvPerMonth, int interviewsPerMonth) {

    public AssistanceProperties {
        provider = provider == null ? "" : provider.strip();
        claudeKey = claudeKey == null ? "" : claudeKey.strip();
        if (monthlyBudget == null || monthlyBudget.signum() <= 0) {
            throw new IllegalArgumentException("JOBKIBAR_AI_MONTHLY_BUDGET doit être un montant positif, en dollars.");
        }
        if (lettersPerMonth < 1 || cvPerMonth < 1 || interviewsPerMonth < 1) {
            throw new IllegalArgumentException(
                    "jobkibar.assistance.letters-per-month, cv-per-month et interviews-per-month doivent être "
                            + "au moins 1.");
        }
    }

    long monthlyBudgetMicros() {
        return monthlyBudget.movePointRight(6).longValue();
    }

    /** Masque la clé : un record affiche sinon tous ses champs. */
    @Override
    public String toString() {
        return "AssistanceProperties[provider=" + provider + ", monthlyBudget=" + monthlyBudget + ", lettersPerMonth="
                + lettersPerMonth + ", cvPerMonth=" + cvPerMonth + ", interviewsPerMonth="
                + interviewsPerMonth + "]";
    }
}
