package bf.jobkibar.reporting.application;

import bf.jobkibar.common.exception.ApiException;
import bf.jobkibar.common.exception.FieldViolation;
import bf.jobkibar.reporting.application.CommercialReportResponse.Change;
import bf.jobkibar.reporting.application.CommercialReportResponse.MonthTotal;
import bf.jobkibar.reporting.infrastructure.CommercialFigures;
import bf.jobkibar.reporting.infrastructure.DashboardFigures;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.stream.IntStream;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class CommercialReportService {

    static final int MAX_DAYS = 366;
    /** Au-delà, l'évolution se lit par mois. */
    private static final int MAX_DAILY_POINTS = 31;
    private static final int MONTHS = 6;

    private final CommercialFigures figures;
    private final DashboardFigures accounts;
    private final Clock clock;

    CommercialReportService(CommercialFigures figures, DashboardFigures accounts, Clock clock) {
        this.figures = figures;
        this.accounts = accounts;
        this.clock = clock;
    }

    /**
     * @param requestedFrom premier jour, ou {@code null} pour le début du mois de fin
     * @param requestedTo dernier jour, ou {@code null} pour aujourd'hui
     */
    public CommercialReportResponse report(LocalDate requestedFrom, LocalDate requestedTo) {
        LocalDate today = LocalDate.now(clock.withZone(ZoneOffset.UTC));
        LocalDate to = requestedTo == null ? today : requestedTo;
        LocalDate from = requestedFrom == null ? to.withDayOfMonth(1) : requestedFrom;
        long days = ChronoUnit.DAYS.between(from, to) + 1;
        if (days < 1 || days > MAX_DAYS || to.isAfter(today)) {
            throw ApiException.invalid(List.of(new FieldViolation("from", "InvalidPeriod",
                    "La période va d'un jour à un an, et finit aujourd'hui au plus tard.")));
        }
        LocalDate previousTo = from.minusDays(1);
        LocalDate previousFrom = from.minusDays(days);
        Instant end = endOf(to);
        Instant previousEnd = endOf(previousTo);
        return new CommercialReportResponse(from, to,
                new Change(accounts.premiumSubscribersAt(end), accounts.premiumSubscribersAt(previousEnd)),
                new Change(figures.confirmedPayments(from, to), figures.confirmedPayments(previousFrom, previousTo)),
                new Change(accounts.candidatesAt(end), accounts.candidatesAt(previousEnd)),
                new Change(figures.runningAdvertisers(to), figures.runningAdvertisers(previousTo)),
                new Change(figures.runningCampaigns(to), figures.runningCampaigns(previousTo)),
                figures.revenue(from, to),
                figures.revenue(previousFrom, previousTo),
                figures.revenueSeries(from, to, days > MAX_DAILY_POINTS),
                figures.subscribersByPlan(end),
                figures.salesByPlan(from, to),
                figures.paymentsByMethod(from, to),
                figures.paymentsByStatus(from, to),
                figures.campaignsByState(today),
                figures.audience(from, to),
                figures.audience(previousFrom, previousTo),
                figures.placements(from, to, today),
                candidatesByMonth(YearMonth.from(to)));
    }

    /** Fin de cette journée, ou maintenant si elle n'est pas finie : une période à venir n'est pas encore commencée. */
    private Instant endOf(LocalDate day) {
        Instant end = day.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant();
        Instant now = clock.instant();
        return end.isAfter(now) ? now : end;
    }

    private List<MonthTotal> candidatesByMonth(YearMonth last) {
        return IntStream.rangeClosed(1 - MONTHS, 0).mapToObj(last::plusMonths)
                .map(month -> new MonthTotal(month, accounts.candidatesAt(endOf(month.atEndOfMonth())))).toList();
    }
}
