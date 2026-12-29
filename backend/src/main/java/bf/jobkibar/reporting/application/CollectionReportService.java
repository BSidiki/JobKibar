package bf.jobkibar.reporting.application;

import bf.jobkibar.recruitment.application.NoticeAdministrationService;
import bf.jobkibar.reference.domain.OrganizationSector;
import bf.jobkibar.reporting.application.DashboardResponse.Indicator;
import bf.jobkibar.reporting.application.DashboardResponse.MonthCount;
import bf.jobkibar.reporting.application.ReferenceUsageResponse.SectorUsage;
import bf.jobkibar.reporting.infrastructure.CollectionFigures;
import bf.jobkibar.reporting.infrastructure.CollectionFigures.ReferenceTable;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class CollectionReportService {

    private static final Duration COMPARISON = Duration.ofDays(30);
    /** Mois en cours compris. */
    private static final int MONTHS = 6;

    private final CollectionFigures figures;
    private final NoticeAdministrationService notices;
    private final Clock clock;

    CollectionReportService(CollectionFigures figures, NoticeAdministrationService notices, Clock clock) {
        this.figures = figures;
        this.notices = notices;
        this.clock = clock;
    }

    public CollectionOverviewResponse overview() {
        Clock utc = clock.withZone(ZoneOffset.UTC);
        return new CollectionOverviewResponse(
                growth(ReferenceTable.SOURCE), growth(ReferenceTable.ORGANIZATION), growth(ReferenceTable.CATEGORY),
                OrganizationSector.values().length, notices.countDuplicatePairs(),
                figures.collectedNotices(LocalDate.now(utc).atStartOfDay(ZoneOffset.UTC).toInstant()),
                figures.sourceStates(), collectedByMonth(YearMonth.now(utc)), figures.lastCollectedAt());
    }

    public ReferenceUsageResponse usage() {
        Map<OrganizationSector, SectorUsage> sectors = figures.sectorUsage().stream()
                .collect(Collectors.toMap(SectorUsage::sector, Function.identity()));
        return new ReferenceUsageResponse(figures.sourceUsage(), figures.categoryUsage(),
                Arrays.stream(OrganizationSector.values())
                        .map(sector -> sectors.getOrDefault(sector, new SectorUsage(sector, 0, 0)))
                        .toList());
    }

    private Indicator growth(ReferenceTable table) {
        Instant now = clock.instant();
        return new Indicator(figures.activeCreatedBefore(table, now),
                figures.activeCreatedBefore(table, now.minus(COMPARISON)));
    }

    private List<MonthCount> collectedByMonth(YearMonth current) {
        return IntStream.range(0, MONTHS)
                .mapToObj(index -> current.minusMonths(MONTHS - 1L - index))
                .map(month -> new MonthCount(month, figures.collectedBetween(startOf(month), startOf(month.plusMonths(1)))))
                .toList();
    }

    private static Instant startOf(YearMonth month) {
        return month.atDay(1).atStartOfDay(ZoneOffset.UTC).toInstant();
    }
}
