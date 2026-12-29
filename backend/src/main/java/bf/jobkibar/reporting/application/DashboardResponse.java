package bf.jobkibar.reporting.application;

import java.time.YearMonth;
import java.util.List;

/** Tableau de bord général. Des totaux seulement, sans aucune donnée personnelle. */
public record DashboardResponse(
        Indicator publishedNotices,
        Indicator candidates,
        Indicator organizations,
        Indicator premiumSubscribers,
        List<MonthCount> publishedByMonth,
        List<CountryCount> publishedByCountry) {

    /** Valeur actuelle, et valeur trente jours plus tôt. */
    public record Indicator(long total, long thirtyDaysAgo) {
    }

    /** Avis en ligne à la fin de ce mois, ou maintenant pour le mois en cours. */
    public record MonthCount(YearMonth month, long count) {
    }

    /** Un pays sans avis en ligne est présent, avec zéro. */
    public record CountryCount(String countryCode, String countryName, long count) {
    }
}
