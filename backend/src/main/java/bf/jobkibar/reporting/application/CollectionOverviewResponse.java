package bf.jobkibar.reporting.application;

import bf.jobkibar.reporting.application.DashboardResponse.Indicator;
import bf.jobkibar.reporting.application.DashboardResponse.MonthCount;
import java.time.Instant;
import java.util.List;

/**
 * Tableau de bord de la collecte et des référentiels.
 *
 * @param duplicates       paires d'avis à comparer
 * @param collectedByMonth offres déposées par la collecte pendant chaque mois
 * @param lastCollectedAt  dernier dépôt de la collecte ; absent s'il n'y en a jamais eu
 */
public record CollectionOverviewResponse(
        Indicator sources,
        Indicator organizations,
        Indicator categories,
        long sectors,
        long duplicates,
        CollectedNotices collected,
        SourceStates sourceStates,
        List<MonthCount> collectedByMonth,
        Instant lastCollectedAt) {

    /**
     * Avis déposés par la collecte, d'après leur statut actuel.
     *
     * @param detected   tous, quel que soit leur statut
     * @param today      déposés depuis minuit, en UTC
     * @param toComplete brouillons auxquels il manque une information obligatoire
     * @param toReview   brouillons complets, pas encore relus
     * @param inReview   en validation
     * @param ready      validés, à publier
     * @param setAside   rejetés ou archivés
     */
    public record CollectedNotices(
            long detected, long today, long toComplete, long toReview, long inReview, long ready, long setAside) {
    }

    /** Les trois états s'excluent : une source désactivée n'est jamais collectée, même autorisée. */
    public record SourceStates(long authorized, long unauthorized, long inactive) {
    }
}
