package bf.jobkibar.settings;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bf.jobkibar.common.security.Roles;
import bf.jobkibar.payment.application.PaymentService;
import bf.jobkibar.settings.application.PlatformSettingsService;
import bf.jobkibar.support.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/** Chaque test est annulé à la fin : les réglages des autres classes ne changent pas. */
@Transactional
class PlatformSettingsIT extends IntegrationTest {

    private static final String SETTINGS = "/api/v1/admin/settings";
    private static final String CAMPAIGNS = "/api/v1/public/campaigns?placement=LISTE&country=BF";
    private static final String METHODS = "/api/v1/public/premium/payment-methods";

    @Autowired
    private PlatformSettingsService settings;
    @Autowired
    private PaymentService payments;

    private String bearer;

    @BeforeEach
    void logIn() throws Exception {
        bearer = bearerFor(Roles.SUPER_ADMIN);
    }

    @Test
    @DisplayName("Au départ tout est permis, et un changement est consigné")
    void recordsChanges() throws Exception {
        call(get(SETTINGS), bearer).andExpect(status().isOk())
                .andExpect(jsonPath("$.advertisingEnabled").value(true))
                .andExpect(jsonPath("$.alertEmailsEnabled").value(true))
                .andExpect(jsonPath("$.mailConfigured").value(true));
        long version = settings.current().getVersion();

        save(version, false, true, true).andExpect(status().isOk())
                .andExpect(jsonPath("$.advertisingEnabled").value(false));
        call(get("/api/v1/admin/audit-log?type=SETTINGS"), bearer)
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].detail").value("Publicités : oui → non"));

        // Page ouverte avant ce changement.
        save(version, true, true, true).andExpect(status().isConflict());
        assertThat(settings.current().isAdvertisingEnabled()).isFalse();
    }

    @Test
    @DisplayName("Sans publicité autorisée, aucune campagne n'est montrée")
    void stopsAdvertising() throws Exception {
        jdbc.update("""
                with buyer as (insert into advertiser (name) values ('Essai') returning id),
                    sold as (insert into campaign (advertiser_id, name, placement, start_date, end_date, title_fr,
                            text_fr, target_url, price, status)
                        select id, 'Essai', 'LISTE', current_date - 1, current_date + 1, 'Titre', 'Texte',
                            'https://exemple.test/', 1000, 'ACTIVE' from buyer returning id)
                insert into campaign_country (campaign_id, country_id)
                select sold.id, country.id from sold, country where country.code = 'BF'
                """);
        mvc.perform(get(CAMPAIGNS)).andExpect(jsonPath("$.campaigns", hasSize(1)))
                .andExpect(jsonPath("$.networkAds").value(true));
        save(settings.current().getVersion(), false, true, true).andExpect(status().isOk());
        mvc.perform(get(CAMPAIGNS)).andExpect(status().isOk()).andExpect(jsonPath("$.campaigns", hasSize(0)))
                .andExpect(jsonPath("$.networkAds").value(false));
    }

    @Test
    @DisplayName("Un opérateur retiré n'est plus proposé ; sans aucun opérateur, plus rien n'est en vente")
    void limitsPaymentMethods() throws Exception {
        save(settings.current().getVersion(), true, true, false).andExpect(status().isOk());
        mvc.perform(get(METHODS)).andExpect(jsonPath("$", contains("ORANGE_MONEY")));
        assertThat(payments.isOpen()).isTrue();

        save(settings.current().getVersion(), true, false, false).andExpect(status().isOk());
        mvc.perform(get(METHODS)).andExpect(jsonPath("$", hasSize(0)));
        assertThat(payments.isOpen()).isFalse();
    }

    private ResultActions save(long version, boolean advertising, boolean orange, boolean others) throws Exception {
        return call(json(put(SETTINGS), """
                {"version": %d, "advertisingEnabled": %b, "alertEmailsEnabled": true, "orangeMoneyEnabled": %b,
                 "moovMoneyEnabled": %b, "corisMoneyEnabled": %b, "waveEnabled": %b}
                """.formatted(version, advertising, orange, others, others, others)), bearer);
    }
}
