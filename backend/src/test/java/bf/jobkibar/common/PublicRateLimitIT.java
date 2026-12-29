package bf.jobkibar.common;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bf.jobkibar.support.IntegrationTest;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.test.web.servlet.ResultActions;

class PublicRateLimitIT extends IntegrationTest {

    private static final String COUNTRIES = "/api/v1/public/countries";

    @Value("${jobkibar.public-limits.requests-per-minute}")
    private int requests;
    @Value("${jobkibar.public-limits.downloads-per-minute}")
    private int downloads;

    @Test
    @DisplayName("Une adresse trop active est refusée un instant, sans gêner les autres ni les autres routes")
    void limitsConsultation() throws Exception {
        for (int i = 0; i < requests; i++) {
            from("203.0.113.50", COUNTRIES).andExpect(status().isOk());
        }
        assertRefused(from("203.0.113.50", COUNTRIES));
        assertRefused(from("203.0.113.50", "/api/v1/public/notices"));

        from("203.0.113.51", COUNTRIES).andExpect(status().isOk());
        // Un prestataire de paiement n'est jamais refusé pour ses notifications.
        mvc.perform(post("/api/v1/public/payments/notifications/inconnu").content("JK-A").with(request -> {
            request.setRemoteAddr("203.0.113.50");
            return request;
        })).andExpect(status().isNotFound());
        from("203.0.113.50", "/api/v1/health").andExpect(status().isOk());
        assertUnauthenticated(from("203.0.113.50", "/api/v1/admin/notices"));
    }

    @Test
    @DisplayName("Les PDF ont une limite plus basse, qui laisse la consultation ouverte")
    void limitsDownloads() throws Exception {
        String document = "/api/v1/public/notices/" + UUID.randomUUID() + "/documents/" + UUID.randomUUID();
        for (int i = 0; i < downloads; i++) {
            from("203.0.113.52", document).andExpect(status().isNotFound());
        }
        assertRefused(from("203.0.113.52", document));
        from("203.0.113.52", COUNTRIES).andExpect(status().isOk());
    }

    private ResultActions from(String address, String path) throws Exception {
        return mvc.perform(get(path).with(request -> {
            request.setRemoteAddr(address);
            return request;
        }));
    }

    private static void assertRefused(ResultActions result) throws Exception {
        result.andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.code").value("TOO_MANY_REQUESTS"));
    }
}
