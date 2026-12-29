package bf.jobkibar.reporting.application;

import bf.jobkibar.advertising.domain.CampaignState;
import bf.jobkibar.advertising.domain.Placement;
import bf.jobkibar.payment.domain.PaymentMethod;
import bf.jobkibar.payment.domain.PaymentStatus;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

/**
 * Activité commerciale d'une période, comparée à la période de même durée qui la précède. Des totaux seulement, sans donnée
 * personnelle. Les montants sont en francs CFA.
 *
 * @param revenueSeries par jour jusqu'à 31 jours, par mois au-delà
 * @param subscribersByPlan abonnés en cours à la fin de la période
 * @param candidatesByMonth comptes existants à la fin de chacun des six derniers mois
 */
public record CommercialReportResponse(
        LocalDate from,
        LocalDate to,
        Change subscribers,
        Change payments,
        Change candidates,
        Change advertisers,
        Change runningCampaigns,
        Revenue revenue,
        Revenue previousRevenue,
        List<RevenuePoint> revenueSeries,
        List<PlanCount> subscribersByPlan,
        List<PlanSales> salesByPlan,
        List<MethodSales> paymentsByMethod,
        List<StatusCount> paymentsByStatus,
        List<StateCount> campaignsByState,
        Audience audience,
        Audience previousAudience,
        List<PlacementAudience> placements,
        List<MonthTotal> candidatesByMonth) {

    public record Change(long total, long previous) {
    }

    /**
     * @param premium paiements confirmés pendant la période
     * @param campaigns montants convenus des campagnes commencées pendant la période : JobKibar n'encaisse rien pour elles
     */
    public record Revenue(BigDecimal premium, BigDecimal campaigns) {
    }

    /** @param start premier jour du point : un jour ou un mois */
    public record RevenuePoint(LocalDate start, BigDecimal premium, BigDecimal campaigns) {
    }

    public record PlanCount(String plan, long count) {
    }

    public record PlanSales(String plan, long count, BigDecimal amount) {
    }

    /** @param method absent des paiements antérieurs au choix du moyen */
    public record MethodSales(PaymentMethod method, long count, BigDecimal amount) {
    }

    /** Paiements commencés pendant la période. */
    public record StatusCount(PaymentStatus status, long count) {
    }

    public record StateCount(CampaignState state, long count) {
    }

    public record Audience(long views, long clicks) {
    }

    /** @param running campagnes en cours aujourd'hui */
    public record PlacementAudience(Placement placement, long running, long views, long clicks) {
    }

    public record MonthTotal(YearMonth month, long count) {
    }
}
