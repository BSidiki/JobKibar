package bf.jobkibar.common.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.constraints.Min;
import java.time.Clock;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Limite les requêtes de consultation publique venant d'une même adresse, et plus strictement les PDF, bien plus
 * lourds. Les seuils sont larges et la période courte : beaucoup d'abonnés mobiles partagent une même adresse, et un
 * visiteur refusé à tort ne doit attendre qu'un instant.
 */
@Configuration
class PublicRateLimit implements WebMvcConfigurer {

    static final Duration PERIOD = Duration.ofMinutes(1);

    private final AddressQuota requests;
    private final AddressQuota downloads;

    PublicRateLimit(Limits limits, Clock clock) {
        this.requests = new AddressQuota(clock, limits.requestsPerMinute(), PERIOD,
                "Trop de requêtes depuis votre connexion. Réessayez dans une minute.");
        this.downloads = new AddressQuota(clock, limits.downloadsPerMinute(), PERIOD,
                "Trop de téléchargements depuis votre connexion. Réessayez dans une minute.");
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // Un prestataire de paiement notifie tous les achats depuis les mêmes adresses.
        registry.addInterceptor(limitedBy(requests)).addPathPatterns("/api/v1/public/**")
                .excludePathPatterns("/api/v1/public/payments/notifications/**");
        registry.addInterceptor(limitedBy(downloads)).addPathPatterns("/api/v1/public/notices/*/documents/*");
    }

    @Scheduled(fixedDelayString = "PT1M")
    void forgetExpired() {
        requests.forgetExpired();
        downloads.forgetExpired();
    }

    private static HandlerInterceptor limitedBy(AddressQuota quota) {
        return new HandlerInterceptor() {
            @Override
            public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
                quota.acquire(request.getRemoteAddr());
                return true;
            }
        };
    }

    @Validated
    @ConfigurationProperties("jobkibar.public-limits")
    record Limits(@Min(1) int requestsPerMinute, @Min(1) int downloadsPerMinute) {
    }
}
