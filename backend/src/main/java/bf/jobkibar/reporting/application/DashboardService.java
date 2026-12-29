package bf.jobkibar.reporting.application;

import bf.jobkibar.reporting.application.DashboardResponse.Indicator;
import bf.jobkibar.reporting.application.DashboardResponse.MonthCount;
import bf.jobkibar.reporting.infrastructure.DashboardFigures;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.function.ToLongFunction;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class DashboardService {

    private static final Duration COMPARISON = Duration.ofDays(30);
    /** Mois en cours compris. */
    private static final int MONTHS = 6;

    private final DashboardFigures figures;
    private final Clock clock;

    public DashboardService(DashboardFigures figures, Clock clock) {
        this.figures = figures;
        this.clock = clock;
    }

    public DashboardResponse dashboard() {
        Instant now = clock.instant();
        long published = figures.publishedNotices();
        return new DashboardResponse(
                new Indicator(published, figures.publishedNoticesAt(now.minus(COMPARISON))),
                compare(figures::candidatesAt, now),
                compare(figures::organizationsAt, now),
                compare(figures::premiumSubscribersAt, now),
                publishedByMonth(YearMonth.now(clock.withZone(ZoneOffset.UTC)), published),
                figures.publishedByCountry());
    }

    private static Indicator compare(ToLongFunction<Instant> countAt, Instant now) {
        return new Indicator(countAt.applyAsLong(now), countAt.applyAsLong(now.minus(COMPARISON)));
    }

    private List<MonthCount> publishedByMonth(YearMonth current, long published) {
        List<MonthCount> months = new ArrayList<>();
        for (int back = MONTHS - 1; back > 0; back--) {
            YearMonth month = current.minusMonths(back);
            Instant end = month.plusMonths(1).atDay(1).atStartOfDay(ZoneOffset.UTC).toInstant();
            months.add(new MonthCount(month, figures.publishedNoticesAt(end)));
        }
        months.add(new MonthCount(current, published));
        return months;
    }
}
