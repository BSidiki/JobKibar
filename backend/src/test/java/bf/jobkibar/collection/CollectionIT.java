package bf.jobkibar.collection;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bf.jobkibar.common.security.Roles;
import bf.jobkibar.support.IntegrationTest;
import java.util.ArrayList;
import java.util.List;
import tools.jackson.databind.ObjectMapper;
import com.jayway.jsonpath.JsonPath;
import jakarta.persistence.EntityManager;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

/** Chaque test est annulé à la fin : les requêtes MockMvc partagent sa transaction. */
@Transactional
class CollectionIT extends IntegrationTest {

    private static final String DEPOSIT = "/api/v1/collection/notices";
    private static final String SOURCES = "/api/v1/collection/sources";
    private static final String ADMIN = "/api/v1/admin/notices";
    private static final String IMPORT = "/api/v1/admin/collection/notices";
    private static final String OFFER = "https://emploi.exemple.test/offre?id=12";
    private static final LocalDate TODAY = LocalDate.now(ZoneOffset.UTC);

    @Autowired
    private ObjectMapper mapper;
    @Autowired
    private EntityManager entityManager;
    @Value("${jobkibar.collection.key}")
    private String key;
    @Value("${jobkibar.collection.daily-limit}")
    private int dailyLimit;

    private String admin;
    private String sourceId;

    @BeforeEach
    void prepare() throws Exception {
        admin = bearerFor(Roles.ADMIN_RECRUITMENT);
        sourceId = source("Site autorisé", "https://www.exemple.test/emplois", true, true);
    }

    @Test
    @DisplayName("Une offre déposée devient un brouillon reconnaissable, jamais public, que seul un administrateur publie")
    void depositsDraftForHumanReview() throws Exception {
        String organizationId = organization("Office de Santé", "OSB", "BF");
        Map<String, Object> offer = offer("Infirmier");
        offer.putAll(Map.of("description", "Texte original", "language", "FR", "organizationName", "office de sante",
                "countryCode", "BF", "categoryCode", "SANTE_SOCIAL", "publicationDate", TODAY.toString(),
                "status", "PUBLIE"));
        String id = read(deposit(offer).andExpect(status().isCreated())
                .andExpect(jsonPath("$.outcome").value("CREATED")), "$.noticeId");
        flush();

        asAdmin(get(ADMIN + "/" + id)).andExpect(jsonPath("$.status").value("BROUILLON"))
                .andExpect(jsonPath("$.collectedAt").isNotEmpty())
                .andExpect(jsonPath("$.collectedOrganization").value("office de sante"))
                .andExpect(jsonPath("$.organizationId").value(organizationId))
                .andExpect(jsonPath("$.countryCode").value("BF"))
                .andExpect(jsonPath("$.categoryCode").value("SANTE_SOCIAL"))
                .andExpect(jsonPath("$.sourceId").value(sourceId))
                .andExpect(jsonPath("$.sourceUrl").value(OFFER))
                .andExpect(jsonPath("$.missingFields", hasSize(0)));
        asAdmin(get(ADMIN + "/" + id + "/history")).andExpect(jsonPath("$.content[*].action", contains("COLLECT")))
                .andExpect(jsonPath("$.content[0].actorId").isEmpty());
        mvc.perform(get("/api/v1/public/notices/" + id)).andExpect(status().isNotFound());

        for (String action : new String[] {"SUBMIT", "VALIDATE", "PUBLISH"}) {
            apply(id, action).andExpect(status().isOk());
        }
        mvc.perform(get("/api/v1/public/notices/" + id)).andExpect(status().isOk())
                .andExpect(jsonPath("$.collectedAt").doesNotExist())
                .andExpect(jsonPath("$.collectedOrganization").doesNotExist());
    }

    @Test
    @DisplayName("La clé du collecteur n'ouvre pas l'administration, et un administrateur n'utilise pas la collecte")
    void collectorKeyOnlyDeposits() throws Exception {
        String id = read(deposit(offer("Infirmier")), "$.noticeId");
        String transition = "{\"action\": \"SUBMIT\", \"version\": 0}";
        for (MockHttpServletRequestBuilder request : new MockHttpServletRequestBuilder[] {
                get(ADMIN), get(ADMIN + "/" + id), get("/api/v1/admin/sources"),
                json(post(ADMIN), "{\"title\": \"x\"}"),
                json(put(ADMIN + "/" + id), "{\"title\": \"x\", \"version\": 0}"),
                json(post(ADMIN + "/" + id + "/transitions"), transition)}) {
            assertUnauthenticated(asCollector(request));
        }

        String superAdmin = bearerFor(Roles.SUPER_ADMIN);
        for (String authorization : new String[] {admin, superAdmin, "Bearer " + key + "x", "Bearer x"}) {
            assertUnauthenticated(mvc.perform(get(SOURCES).header("Authorization", authorization)));
            assertUnauthenticated(mvc.perform(json(post(DEPOSIT), "{}").header("Authorization", authorization)));
        }
        assertUnauthenticated(mvc.perform(get(SOURCES)));
        assertUnauthenticated(mvc.perform(json(post(DEPOSIT), "{}")));
    }

    @Test
    @DisplayName("Seules les sources actives et autorisées sont proposées et acceptées")
    void refusesUnauthorizedSources() throws Exception {
        String forbidden = source("Interdite", "https://interdit.test", false, true);
        String inactive = source("Désactivée", "https://inactif.test", true, false);

        asCollector(get(SOURCES)).andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].id", hasItem(sourceId)))
                .andExpect(jsonPath("$.content[*].id", not(hasItem(forbidden))))
                .andExpect(jsonPath("$.content[*].id", not(hasItem(inactive))));
        asCollector(get(SOURCES).param("sort", "createdAt")).andExpect(status().isBadRequest());

        assertRefused(from(forbidden, "https://interdit.test/1"), "sourceId", "CollectionNotAuthorized");
        assertRefused(from(inactive, "https://inactif.test/1"), "sourceId", "CollectionNotAuthorized");
        assertRefused(from(UUID.randomUUID().toString(), OFFER), "sourceId", "CollectionNotAuthorized");
        assertThat(jdbc.queryForObject("select count(*) from recruitment_notice", Integer.class)).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {"https://autre.test/1", "https://fauxexemple.test/1", "https://exemple.test.autre.test/1",
            "https://exemple.test@autre.test/1"})
    @DisplayName("Une adresse hors du site de la source est refusée")
    void refusesAddressOutsideSource(String address) throws Exception {
        assertRefused(from(sourceId, address), "sourceUrl", "OutsideSource");
    }

    @Test
    void validatesOffer() throws Exception {
        asCollector(json(post(DEPOSIT), "{}")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field", containsInAnyOrder("sourceId", "sourceUrl", "title")));
        assertRefused(with("countryCode", "FR"), "countryCode", "UnknownReference");
        assertRefused(with("categoryCode", "INCONNUE"), "categoryCode", "UnknownReference");
        assertRefused(with("deadline", TODAY.minusDays(1).toString()), "deadline", "DeadlinePassed");
        deposit(with("deadline", TODAY.toString())).andExpect(status().isCreated());
    }

    @ParameterizedTest
    @CsvSource({
            "https://emploi.exemple.test/offre?id=12, true",
            "http://www.EMPLOI.exemple.test/offre/?id=12, false",
            "http://EMPLOI.exemple.test/offre?id=12&utm_source=x&utm_medium=y, true",
            "https://emploi.exemple.test/offre?utm_source=x&id=12#haut, true",
            "https://emploi.exemple.test/offre?id=12#/poste/3, false",
            "https://emploi.exemple.test/offre?id=13, false",
            "https://emploi.exemple.test/OFFRE?id=12, false",
    })
    @DisplayName("La même page est reconnue malgré les variantes d'écriture de son adresse")
    void recognizesSamePage(String address, boolean known) throws Exception {
        String id = read(deposit(offer("Infirmier")), "$.noticeId");
        flush();
        Map<String, Object> again = from(sourceId, address);
        again.put("title", "Autre formulation");
        ResultActions result = deposit(again);
        if (known) {
            result.andExpect(status().isOk()).andExpect(jsonPath("$.outcome").value("ALREADY_KNOWN"))
                    .andExpect(jsonPath("$.noticeId").value(id)).andExpect(jsonPath("$.title").value("Infirmier"));
        } else {
            result.andExpect(status().isCreated());
        }
    }

    @Test
    @DisplayName("Une offre archivée ou dont le lien a été corrigé n'est pas proposée de nouveau")
    void neverProposesTwice() throws Exception {
        String id = read(deposit(offer("Infirmier")), "$.noticeId");
        flush();
        asAdmin(json(put(ADMIN + "/" + id), mapper.writeValueAsString(Map.of("title", "Corrigé", "version", 0,
                "sourceUrl", "https://ailleurs.test/original")))).andExpect(status().isOk());
        apply(id, "ARCHIVE").andExpect(status().isOk());
        flush();
        deposit(offer("Infirmier")).andExpect(status().isOk()).andExpect(jsonPath("$.noticeId").value(id));
    }

    @Test
    @DisplayName("Un avis saisi à la main avec le même lien est reconnu")
    void recognizesManualNotice() throws Exception {
        String id = read(manual("Saisi à la main", OFFER), "$.id");
        deposit(offer("Infirmier")).andExpect(status().isOk()).andExpect(jsonPath("$.noticeId").value(id));
    }

    @Test
    @DisplayName("Plusieurs offres d'une même page se distinguent par leur référence")
    void distinguishesOffersOfSamePage() throws Exception {
        for (String reference : new String[] {"poste-1", "poste-2"}) {
            Map<String, Object> offer = with("reference", reference);
            deposit(offer).andExpect(status().isCreated());
            deposit(offer).andExpect(status().isOk());
        }
    }

    @Test
    @DisplayName("Un organisme inconnu, ambigu ou d'un autre pays reste à choisir")
    void neverGuessesOrganization() throws Exception {
        organization("Croix Bleue", "CB", "ML");
        organization("Croix Bleue", "CBN", "NE");
        assertOrganization("Croix Bleue", null, null);
        assertOrganization("Croix", "ML", null);
        assertOrganization("Croix Bleue", "BF", null);
        assertOrganization("CROIX BLEUE", "ML", "Croix Bleue");
        assertOrganization("cbn", null, "Croix Bleue");
    }

    @Test
    @DisplayName("Les doublons possibles sont signalés à l'administrateur, sans rien écarter")
    void reportsPossibleDuplicates() throws Exception {
        Map<String, Object> offer = offer("Recrutement d'infirmiers");
        offer.put("countryCode", "BF");
        offer.put("organizationName", "Clinique inconnue");
        String id = read(deposit(offer), "$.noticeId");
        String similar = read(manual("Avis de recrutement d’INFIRMIERS", "https://journal.test/7"), "$.id");
        String samePage = read(manual("Tout autre titre", OFFER + "#haut"), "$.id");
        manual("Comptable principal", "https://journal.test/8");
        Map<String, Object> elsewhere = from(sourceId, "https://exemple.test/99");
        elsewhere.putAll(Map.of("title", "Recrutement d'infirmiers", "countryCode", "NE"));
        deposit(elsewhere);
        flush();

        asAdmin(get(ADMIN + "/" + id + "/duplicates")).andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", contains(samePage, similar)))
                .andExpect(jsonPath("$[0].status").value("BROUILLON"));
        asAdmin(get(ADMIN + "/" + similar + "/duplicates"))
                .andExpect(jsonPath("$[*].organizationName", hasItem("Clinique inconnue")));
        asAdmin(get(ADMIN + "/" + UUID.randomUUID() + "/duplicates")).andExpect(status().isNotFound());
        mvc.perform(get(ADMIN + "/" + id + "/duplicates").header("Authorization", bearerFor(Roles.ADMIN_COMMERCIAL)))
                .andExpect(status().isForbidden());

        asAdmin(get(ADMIN).param("collected", "true")).andExpect(jsonPath("$.totalElements").value(2));
        asAdmin(get(ADMIN).param("collected", "false")).andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.content[0].collectedAt").isEmpty());
        asAdmin(get(ADMIN)).andExpect(jsonPath("$.totalElements").value(5));
    }

    @Test
    @DisplayName("Les paires à comparer disparaissent quand un avis est écarté ou jugé différent")
    void reviewsDuplicatePairs() throws Exception {
        String pairs = ADMIN + "/duplicates";
        String title = "Zoologue principal du parc";
        String first = read(manual(title, "https://journal.test/z1"), "$.id");
        String second = read(manual("Zoologue principal du parc national", "https://journal.test/z2"), "$.id");
        String third = read(manual("Tout autre poste", "https://journal.test/z1/#haut"), "$.id");
        flush();

        assertThat(pairsOf(first)).containsExactlyInAnyOrder(second, third);
        assertThat(pairsOf(second)).containsExactly(first);

        String body = "{\"firstId\": \"" + second + "\", \"secondId\": \"" + first + "\"}";
        for (int time = 0; time < 2; time++) {
            asAdmin(json(post(pairs + "/distinct"), body)).andExpect(status().isNoContent());
        }
        assertThat(pairsOf(first)).containsExactly(third);
        asAdmin(get(ADMIN + "/" + first + "/duplicates")).andExpect(jsonPath("$[*].id", contains(third)));

        apply(third, "ARCHIVE").andExpect(status().isOk());
        flush();
        assertThat(pairsOf(first)).isEmpty();

        asAdmin(json(post(pairs + "/distinct"), body.replace(second, first))).andExpect(status().isBadRequest());
        asAdmin(json(post(pairs + "/distinct"), body.replace(second, UUID.randomUUID().toString())))
                .andExpect(status().isNotFound());
        String commercial = bearerFor(Roles.ADMIN_COMMERCIAL);
        call(get(pairs), commercial).andExpect(status().isForbidden());
        call(json(post(pairs + "/distinct"), body), commercial).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Deux offres que la source distingue sur une même page ne sont pas à comparer")
    void ignoresDistinctReferencesOfSamePage() throws Exception {
        Map<String, Object> cook = with("reference", "poste-1");
        cook.put("title", "Cuisinier de cantine");
        Map<String, Object> pilot = with("reference", "poste-2");
        pilot.put("title", "Pilote de ligne");
        String id = read(deposit(cook), "$.noticeId");
        deposit(pilot).andExpect(status().isCreated());
        flush();
        assertThat(pairsOf(id)).isEmpty();
    }

    @Test
    @DisplayName("Les brouillons incomplets se filtrent")
    void filtersIncompleteNotices() throws Exception {
        String id = read(deposit(offer("Botaniste")), "$.noticeId");
        flush();
        asAdmin(get(ADMIN).param("collected", "true").param("complete", "false"))
                .andExpect(jsonPath("$.content[*].id", hasItem(id)));
        asAdmin(get(ADMIN).param("collected", "true").param("complete", "true"))
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    /** L'autre avis de chaque paire où figure celui-ci. */
    private List<String> pairsOf(String id) throws Exception {
        String body = asAdmin(get(ADMIN + "/duplicates").param("size", "100")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        List<String> firsts = JsonPath.read(body, "$.content[*].first.id");
        List<String> seconds = JsonPath.read(body, "$.content[*].second.id");
        List<String> others = new ArrayList<>();
        for (int index = 0; index < firsts.size(); index++) {
            if (firsts.get(index).equals(id)) {
                others.add(seconds.get(index));
            } else if (seconds.get(index).equals(id)) {
                others.add(firsts.get(index));
            }
        }
        return others;
    }

    @Test
    @DisplayName("La base refuse elle-même un second dépôt de la même offre")
    void databaseRefusesConcurrentDeposit() throws Exception {
        deposit(offer("Infirmier"));
        flush();
        assertThatThrownBy(() -> jdbc.update("insert into recruitment_notice (status, title, collected_at, collected_url)"
                + " values ('BROUILLON', 'x', now(), ?)", OFFER + "#haut"))
                .isInstanceOf(DataIntegrityViolationException.class).hasMessageContaining("uk_notice_collected");
    }

    @Test
    @DisplayName("Au-delà de la limite quotidienne, une nouvelle offre est refusée et une offre connue reste reconnue")
    void limitsDailyDeposits() throws Exception {
        deposit(offer("Infirmier")).andExpect(status().isCreated());
        flush();
        fillCollection(dailyLimit - 2, "now() - interval '23 hours'");
        fillCollection(50, "now() - interval '25 hours'");
        Map<String, Object> last = from(sourceId, "https://exemple.test/derniere");
        deposit(last).andExpect(status().isCreated());
        flush();

        deposit(last).andExpect(status().isOk());
        deposit(from(sourceId, "https://exemple.test/en-trop")).andExpect(status().isTooManyRequests())
                .andExpect(header().string("Retry-After", "3600"))
                .andExpect(jsonPath("$.code").value("TOO_MANY_REQUESTS"));
    }

    @Test
    @DisplayName("Une offre importée par un administrateur devient un brouillon, sans exiger une source autorisée")
    void importsOfferAsDraft() throws Exception {
        String unauthorized = source("Employeur", "https://employeur.test", false, true);
        String organizationId = organization("Alliance médicale", "ALIMA", "BF");
        Map<String, Object> offer = imported("https://carrieres.employeur.test/poste/7");
        offer.putAll(Map.of("organizationName", "ALIMA (ONG médicale)", "countryCode", "BF", "type", "BOURSE",
                "deadline", TODAY.plusDays(5).toString(), "comment", "Domaine : administration, finances"));
        String id = read(importOffer(offer).andExpect(status().isCreated())
                .andExpect(jsonPath("$.outcome").value("CREATED")), "$.noticeId");
        flush();

        asAdmin(get(ADMIN + "/" + id)).andExpect(jsonPath("$.status").value("BROUILLON"))
                .andExpect(jsonPath("$.collectedAt").isNotEmpty())
                .andExpect(jsonPath("$.collectedOrganization").value("ALIMA (ONG médicale)"))
                .andExpect(jsonPath("$.organizationId").value(organizationId))
                .andExpect(jsonPath("$.sourceId").value(unauthorized))
                .andExpect(jsonPath("$.type").value("BOURSE"));
        asAdmin(get(ADMIN + "/" + id + "/history")).andExpect(jsonPath("$.content[*].action", contains("IMPORT")))
                .andExpect(jsonPath("$.content[0].actorName").isNotEmpty())
                .andExpect(jsonPath("$.content[0].comment").value("Domaine : administration, finances"));
        mvc.perform(get("/api/v1/public/notices/" + id)).andExpect(status().isNotFound());

        importOffer(offer).andExpect(status().isOk()).andExpect(jsonPath("$.outcome").value("ALREADY_KNOWN"))
                .andExpect(jsonPath("$.noticeId").value(id));
    }

    @Test
    @DisplayName("À l'import, une source inconnue ou hésitante reste à choisir")
    void importNeverGuessesSource() throws Exception {
        source("Employeur, emplois", "https://employeur.test/emplois", false, true);
        source("Employeur, bourses", "https://employeur.test/bourses", false, true);
        source("Fermée", "https://ferme.test", true, false);
        for (String address : new String[] {
                "https://inconnu.test/1", "https://employeur.test/1", "https://ferme.test/1"}) {
            String id = read(importOffer(imported(address)).andExpect(status().isCreated()), "$.noticeId");
            flush();
            asAdmin(get(ADMIN + "/" + id)).andExpect(jsonPath("$.sourceId").isEmpty())
                    .andExpect(jsonPath("$.sourceUrl").value(address));
        }
    }

    @Test
    @DisplayName("L'import refuse une offre close ou sans avis d'origine, et reste réservé aux administrateurs du recrutement")
    void validatesAndProtectsImport() throws Exception {
        Map<String, Object> closed = imported("https://employeur.test/1");
        closed.put("deadline", TODAY.minusDays(1).toString());
        importOffer(closed).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].code", contains("DeadlinePassed")));
        importOffer(Map.of("title", "Infirmier")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field", contains("sourceUrl")));

        String body = mapper.writeValueAsString(imported("https://employeur.test/2"));
        mvc.perform(json(post(IMPORT), body).header("Authorization", bearerFor(Roles.ADMIN_COMMERCIAL)))
                .andExpect(status().isForbidden());
        assertUnauthenticated(asCollector(json(post(IMPORT), body)));
        assertUnauthenticated(mvc.perform(json(post(IMPORT), body)));
        assertThat(jdbc.queryForObject("select count(*) from recruitment_notice", Integer.class)).isZero();
    }

    @Test
    @DisplayName("L'import crée l'organisme et la source manquants une seule fois, sans ouvrir la source au collecteur")
    void createsMissingReferences() throws Exception {
        String site = "https://www.bid.test/bourses/";
        references("Banque islamique (BID)", site + 1).andExpect(status().isOk())
                .andExpect(jsonPath("$.organization").isEmpty())
                .andExpect(jsonPath("$.similarOrganizations", hasSize(0)))
                .andExpect(jsonPath("$.newOrganization.name").value("Banque islamique"))
                .andExpect(jsonPath("$.newOrganization.acronym").value("BID"))
                .andExpect(jsonPath("$.newSource.name").value("bid.test"))
                .andExpect(jsonPath("$.newSource.url").value("https://www.bid.test"));
        for (int page = 1; page <= 2; page++) {
            String id = read(importOffer(creating("Banque islamique (BID)", site + page))
                    .andExpect(status().isCreated()), "$.noticeId");
            flush();
            asAdmin(get(ADMIN + "/" + id)).andExpect(jsonPath("$.organizationName").value("Banque islamique"))
                    .andExpect(jsonPath("$.sourceName").value("bid.test"));
        }
        assertThat(jdbc.queryForObject("select count(*) from organization where acronym = 'BID'", Integer.class))
                .isEqualTo(1);
        assertThat(jdbc.queryForList("select collection_authorized from source where url = 'https://www.bid.test'",
                Boolean.class)).containsExactly(false);
        references("Banque islamique (BID)", site + 3)
                .andExpect(jsonPath("$.organization.name").value("Banque islamique"))
                .andExpect(jsonPath("$.newOrganization").isEmpty())
                .andExpect(jsonPath("$.source.name").value("bid.test"))
                .andExpect(jsonPath("$.newSource").isEmpty());
    }

    @Test
    @DisplayName("Un organisme au nom proche est signalé, et celui que choisit l'administrateur est rattaché")
    void proposesSimilarOrganizations() throws Exception {
        String chosen = organization("ALIMA Burkina", "AB", "BF");
        organization("Office de Santé", "OSB", "BF");
        references("ALIMA (ONG)", "https://alima.test/1")
                .andExpect(jsonPath("$.similarOrganizations[*].id", contains(chosen)))
                .andExpect(jsonPath("$.newOrganization.acronym").isEmpty());
        Map<String, Object> offer = imported("https://alima.test/1");
        offer.putAll(Map.of("organizationName", "ALIMA (ONG)", "organizationId", chosen));
        String id = read(importOffer(offer).andExpect(status().isCreated()), "$.noticeId");
        flush();
        asAdmin(get(ADMIN + "/" + id)).andExpect(jsonPath("$.organizationId").value(chosen));
    }

    @Test
    @DisplayName("Importer de nouveau complète le brouillon sans remplacer ce qui est renseigné, ni toucher un autre statut")
    void completesKnownDraft() throws Exception {
        String address = "https://alima.test/1";
        String id = read(importOffer(imported(address)).andExpect(status().isCreated()), "$.noticeId");
        importOffer(creating("ALIMA", address)).andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("COMPLETED"))
                .andExpect(jsonPath("$.noticeId").value(id));
        flush();
        asAdmin(get(ADMIN + "/" + id)).andExpect(jsonPath("$.organizationName").value("ALIMA"))
                .andExpect(jsonPath("$.sourceName").value("alima.test"));
        asAdmin(get(ADMIN + "/" + id + "/history"))
                .andExpect(jsonPath("$.content[*].action", contains("IMPORT", "UPDATE")));

        importOffer(creating("Autre organisme", address)).andExpect(jsonPath("$.outcome").value("ALREADY_KNOWN"));

        String archived = read(importOffer(imported("https://autre.test/1")), "$.noticeId");
        flush();
        apply(archived, "ARCHIVE").andExpect(status().isOk());
        importOffer(creating("Autre organisme", "https://autre.test/1"))
                .andExpect(jsonPath("$.outcome").value("ALREADY_KNOWN"));
        assertThat(jdbc.queryForObject("select count(*) from organization where name = 'Autre organisme'",
                Integer.class)).isZero();
    }

    private Map<String, Object> creating(String organizationName, String address) {
        Map<String, Object> offer = imported(address);
        offer.putAll(Map.of("organizationName", organizationName, "createOrganization", true, "createSource", true));
        return offer;
    }

    private ResultActions references(String organizationName, String address) throws Exception {
        return asAdmin(get("/api/v1/admin/collection/references").param("organizationName", organizationName)
                .param("sourceUrl", address));
    }

    private static Map<String, Object> imported(String address) {
        return new HashMap<>(Map.of("sourceUrl", address, "title", "Infirmier"));
    }

    private ResultActions importOffer(Map<String, Object> offer) throws Exception {
        return asAdmin(json(post(IMPORT), mapper.writeValueAsString(offer)));
    }

    private void fillCollection(int count, String collectedAt) {
        jdbc.update("insert into recruitment_notice (status, title, collected_at, collected_url)"
                + " select 'BROUILLON', 'x', " + collectedAt + ", 'https://exemple.test/' || gen_random_uuid()"
                + " from generate_series(1, ?)", count);
    }

    private void assertOrganization(String name, String countryCode, String expected) throws Exception {
        Map<String, Object> offer = from(sourceId, "https://exemple.test/" + UUID.randomUUID());
        offer.put("organizationName", name);
        offer.put("countryCode", countryCode);
        String id = read(deposit(offer).andExpect(status().isCreated()), "$.noticeId");
        flush();
        asAdmin(get(ADMIN + "/" + id)).andExpect(jsonPath("$.organizationName").value(expected))
                .andExpect(jsonPath("$.collectedOrganization").value(name));
    }

    private void assertRefused(Map<String, Object> offer, String field, String code) throws Exception {
        deposit(offer).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field", contains(field)))
                .andExpect(jsonPath("$.errors[*].code", contains(code)));
    }

    private Map<String, Object> offer(String title) {
        return new HashMap<>(Map.of("sourceId", sourceId, "sourceUrl", OFFER, "title", title));
    }

    private Map<String, Object> from(String source, String address) {
        return new HashMap<>(Map.of("sourceId", source, "sourceUrl", address, "title", "Infirmier"));
    }

    private Map<String, Object> with(String field, Object value) {
        Map<String, Object> offer = offer("Infirmier");
        offer.put(field, value);
        return offer;
    }

    private ResultActions deposit(Map<String, Object> offer) throws Exception {
        return asCollector(json(post(DEPOSIT), mapper.writeValueAsString(offer)));
    }

    private ResultActions manual(String title, String address) throws Exception {
        return asAdmin(json(post(ADMIN), mapper.writeValueAsString(Map.of("title", title, "sourceUrl", address))))
                .andExpect(status().isCreated());
    }

    private String source(String name, String url, boolean authorized, boolean active) throws Exception {
        return read(asAdmin(json(post("/api/v1/admin/sources"), mapper.writeValueAsString(Map.of("name", name,
                "url", url, "collectionAuthorized", authorized, "active", active)))), "$.id");
    }

    private String organization(String name, String acronym, String countryCode) throws Exception {
        UUID country = jdbc.queryForObject("select id from country where code = ?", UUID.class, countryCode);
        return read(asAdmin(json(post("/api/v1/admin/organizations"), mapper.writeValueAsString(Map.of("name", name,
                "acronym", acronym, "countryId", country, "active", true)))), "$.id");
    }

    private ResultActions apply(String id, String action) throws Exception {
        int version = JsonPath.read(asAdmin(get(ADMIN + "/" + id)).andReturn().getResponse().getContentAsString(),
                "$.version");
        return asAdmin(json(post(ADMIN + "/" + id + "/transitions"),
                mapper.writeValueAsString(Map.of("action", action, "version", version))));
    }

    private ResultActions asAdmin(MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request.header("Authorization", admin));
    }

    private ResultActions asCollector(MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request.header("Authorization", "Bearer " + key));
    }

    /** Simule des requêtes indépendantes : la prochaine lecture vient de la base. */
    private void flush() {
        entityManager.flush();
        entityManager.clear();
    }
}
