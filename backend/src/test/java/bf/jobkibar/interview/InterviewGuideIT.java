package bf.jobkibar.interview;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bf.jobkibar.common.security.Roles;
import bf.jobkibar.interview.application.InterviewGuide.Question;
import bf.jobkibar.interview.application.InterviewGuide.Section;
import bf.jobkibar.interview.application.InterviewGuideResponse;
import bf.jobkibar.interview.application.InterviewGuideService;
import bf.jobkibar.support.IntegrationTest;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class InterviewGuideIT extends IntegrationTest {

    private static final String GUIDES = "/api/v1/candidate/interview-guides";

    /** Catégories de la migration V5 : les autres tests en créent de plus. */
    private static final List<String> CATEGORIES = List.of("ADMINISTRATION", "COMPTABILITE_FINANCE",
            "BANQUE_ASSURANCE", "RH_DROIT", "INFORMATIQUE_TELECOMS", "SANTE_SOCIAL", "EDUCATION_FORMATION",
            "ONG_DEVELOPPEMENT", "AGRICULTURE_ENVIRONNEMENT", "MINES_ENERGIE_INDUSTRIE", "BTP_ARCHITECTURE",
            "TRANSPORT_LOGISTIQUE", "COMMERCE_MARKETING", "COMMUNICATION_CULTURE", "HOTELLERIE_SERVICES",
            "SECURITE_AUTRES");

    @Autowired
    private InterviewGuideService service;

    private UUID subscriber() throws Exception {
        candidateBearer();
        String email = jdbc.queryForObject("select email from app_user where account_type = 'CANDIDATE' "
                + "order by created_at desc limit 1", String.class);
        makePremium(email);
        return jdbc.queryForObject("select id from app_user where email = ?", UUID.class, email);
    }

    @Test
    @DisplayName("Sans Premium, seule la fiche générale se lit ; les autres montrent leur titre")
    void locksGuides() throws Exception {
        String bearer = candidateBearer();
        call(get(GUIDES), bearer).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(17)))
                .andExpect(jsonPath("$[0].code").value("GENERAL"))
                .andExpect(jsonPath("$[0].title").value("Tous les métiers"))
                .andExpect(jsonPath("$[0].locked").value(false))
                .andExpect(jsonPath("$[0].questions", hasSize(8)))
                .andExpect(jsonPath("$[1].questionCount", greaterThan(0)))
                .andExpect(jsonPath("$[1:].locked", everyItem(is(true))))
                .andExpect(jsonPath("$[1:].questions[*]", hasSize(0)))
                .andExpect(jsonPath("$[1:].sections[*]", hasSize(0)));
        call(get(GUIDES).param("language", "en"), bearer).andExpect(jsonPath("$[0].title").value("All occupations"));
        call(get(GUIDES).param("language", "de"), bearer).andExpect(status().isBadRequest());
        assertUnauthenticated(mvc.perform(get(GUIDES)));
        call(get(GUIDES), bearerFor(Roles.SUPER_ADMIN)).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Chaque catégorie a sa fiche, complète et identique dans les deux langues")
    void coversEveryCategory() throws Exception {
        UUID subscriber = subscriber();
        List<InterviewGuideResponse> french = service.list(subscriber, "fr");
        List<InterviewGuideResponse> english = service.list(subscriber, "en");
        assertThat(french).noneMatch(InterviewGuideResponse::locked).extracting(InterviewGuideResponse::code)
                .containsExactlyElementsOf(Stream.concat(Stream.of("GENERAL"), CATEGORIES.stream()).toList());
        assertThat(shapeOf(english)).isEqualTo(shapeOf(french));
        assertThat(Stream.concat(french.stream(), english.stream()).flatMap(InterviewGuideIT::textsOf))
                .noneMatch(text -> text == null || text.isBlank());
    }

    private static List<String> shapeOf(List<InterviewGuideResponse> guides) {
        return guides.stream().map(guide -> guide.code() + " " + guide.questionCount() + " "
                + guide.sections().stream().map(section -> section.items().size()).toList()).toList();
    }

    private static Stream<String> textsOf(InterviewGuideResponse guide) {
        return Stream.of(Stream.of(guide.title()),
                guide.sections().stream().map(Section::title),
                guide.sections().stream().flatMap(section -> section.items().stream()),
                guide.questions().stream().map(Question::question),
                guide.questions().stream().map(Question::advice),
                guide.questions().stream().map(Question::answer)).flatMap(texts -> texts);
    }
}
