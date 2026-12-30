package bf.jobkibar.reporting.api;

import bf.jobkibar.common.api.PageResponse;
import bf.jobkibar.common.config.OpenApiConfig;
import bf.jobkibar.common.security.Roles;
import bf.jobkibar.payment.domain.DepositStatus;
import bf.jobkibar.payment.domain.PaymentMethod;
import bf.jobkibar.payment.domain.PaymentStatus;
import bf.jobkibar.reporting.application.CommercialReportResponse;
import bf.jobkibar.reporting.application.CommercialReportService;
import bf.jobkibar.reporting.application.DepositRow;
import bf.jobkibar.reporting.application.PaymentFilter;
import bf.jobkibar.reporting.application.PaymentRow;
import bf.jobkibar.reporting.application.SalesService;
import bf.jobkibar.reporting.application.SubscriptionRow;
import bf.jobkibar.reporting.application.SubscriptionState;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin")
@PreAuthorize(Roles.CAN_MANAGE_PREMIUM)
@SecurityRequirement(name = OpenApiConfig.BEARER)
@Tag(name = "Administration : activité commerciale")
public class AdminCommercialController {

    private final CommercialReportService reports;
    private final SalesService sales;

    public AdminCommercialController(CommercialReportService reports, SalesService sales) {
        this.reports = reports;
        this.sales = sales;
    }

    @GetMapping("/commercial")
    @Operation(summary = "Consulter les chiffres commerciaux d'une période",
            description = "Du début du mois à aujourd'hui par défaut, un an au plus. Des totaux, sans donnée personnelle.")
    public CommercialReportResponse report(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return reports.report(from, to);
    }

    @GetMapping("/premium/subscriptions")
    @Operation(summary = "Lister les abonnements", description = "Du plus récent au plus ancien.")
    public PageResponse<SubscriptionRow> subscriptions(@RequestParam(required = false) String q,
            @RequestParam(required = false) SubscriptionState state,
            @ParameterObject @PageableDefault(size = 20) Pageable pageable) {
        return PageResponse.of(sales.subscriptions(q, state, pageable));
    }

    @GetMapping("/premium/deposits")
    @Operation(summary = "Lister les dépôts déclarés par les candidats", description = "Ceux à vérifier d'abord.")
    public PageResponse<DepositRow> deposits(@RequestParam(required = false) String q,
            @RequestParam(required = false) DepositStatus status,
            @ParameterObject @PageableDefault(size = 20) Pageable pageable) {
        return PageResponse.of(sales.deposits(q, status, pageable));
    }

    @GetMapping("/payments")
    @Operation(summary = "Lister les paiements des candidats", description = "Du plus récent au plus ancien.")
    public PageResponse<PaymentRow> payments(@RequestParam(required = false) String q,
            @RequestParam(required = false) PaymentStatus status, @RequestParam(required = false) PaymentMethod method,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @ParameterObject @PageableDefault(size = 20) Pageable pageable) {
        return PageResponse.of(sales.payments(new PaymentFilter(q, status, method, from, to), pageable));
    }

    @GetMapping("/payments/export")
    @Operation(summary = "Exporter les paiements en CSV",
            description = "Les 10 000 plus récents au plus, sans nom ni adresse e-mail.")
    public ResponseEntity<byte[]> export(@RequestParam(required = false) String q,
            @RequestParam(required = false) PaymentStatus status, @RequestParam(required = false) PaymentMethod method,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        String csv = sales.exportPayments(new PaymentFilter(q, status, method, from, to));
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename("paiements-jobkibar.csv").build().toString())
                .body(csv.getBytes(StandardCharsets.UTF_8));
    }
}
