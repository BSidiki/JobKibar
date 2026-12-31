package bf.jobkibar.assistance.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import bf.jobkibar.assistance.application.WritingProvider.Comment;
import bf.jobkibar.assistance.application.WritingProvider.CvReview;
import bf.jobkibar.assistance.application.WritingProvider.Interview;
import bf.jobkibar.assistance.application.WritingProvider.InterviewReview;
import bf.jobkibar.assistance.application.WritingProvider.Question;
import bf.jobkibar.assistance.application.WritingProvider.Suggestion;
import bf.jobkibar.assistance.application.WritingProvider.WritingException;
import bf.jobkibar.assistance.application.WritingProvider.Written;
import bf.jobkibar.assistance.infrastructure.AssistanceLedger;
import bf.jobkibar.common.exception.ApiException;
import bf.jobkibar.common.exception.ErrorCode;
import bf.jobkibar.recruitment.application.PublicNoticeDetail;
import bf.jobkibar.recruitment.application.PublicNoticeService;
import bf.jobkibar.recruitment.domain.NoticeLanguage;
import bf.jobkibar.reference.application.PublicOrganizationResponse;
import bf.jobkibar.subscription.application.PremiumAccess;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Échecs du prestataire : ce qui est rendu au candidat et ce qui est compté dans la dépense. */
class AssistanceServiceTest {

    private static final LocalDate MONTH = LocalDate.of(2027, 1, 1);

    private final UUID user = UUID.randomUUID();
    private final UUID noticeId = UUID.randomUUID();
    private final AssistanceLedger ledger = mock();
    private final PremiumAccess premium = mock();
    private final PublicNoticeService notices = mock();
    private final WritingProvider provider = mock();
    private final Clock clock = Clock.fixed(Instant.parse("2027-01-31T23:59:00Z"), ZoneOffset.UTC);
    private AssistanceService service;

    @BeforeEach
    void prepare() {
        when(provider.code()).thenReturn("essai");
        when(premium.isPremium(user)).thenReturn(true);
        when(ledger.hasConsent(eq(user), eq("essai"), any())).thenReturn(true);
        when(ledger.reserve(eq(user), any(), eq(MONTH), anyInt())).thenReturn(true);
        PublicNoticeDetail notice = new PublicNoticeDetail(noticeId, "Comptable", "Texte", NoticeLanguage.FR,
                new PublicOrganizationResponse(UUID.randomUUID(), "ONG Exemple", null), null, null, null, null, null,
                null, null, null, null, null, null, null, List.of(), null);
        when(notices.get(noticeId)).thenReturn(notice);
        service = service("essai");
    }

    private AssistanceService service(String code) {
        return new AssistanceService(ledger, premium, notices,
                new AssistanceProperties(code, "", BigDecimal.TEN, 10, 5, 3), clock, List.of(provider));
    }

    private void write() {
        service.writeLetter(user, new LetterRequest(noticeId, NoticeLanguage.FR, LetterStyle.CONCIS, "CV", null));
    }

    @Test
    @DisplayName("Panne : la lettre est rendue, le coût éventuel reste compté")
    void givesBackAfterFailure() throws Exception {
        when(provider.writeLetter(any())).thenThrow(new WritingException("panne", false, 0));
        assertThatThrownBy(this::write).isInstanceOfSatisfying(ApiException.class,
                ex -> assertThat(ex.getCode()).isEqualTo(ErrorCode.SERVICE_UNAVAILABLE));
        verify(ledger).giveBack(eq(user), any(), eq(MONTH));
        verify(ledger, never()).spend(any(), anyLong());
    }

    @Test
    @DisplayName("Refus du prestataire : la lettre est comptée, avec son coût")
    void countsRefusal() throws Exception {
        when(provider.writeLetter(any())).thenThrow(new WritingException("refus", true, 900));
        assertThatThrownBy(this::write).isInstanceOfSatisfying(ApiException.class,
                ex -> assertThat(ex.getCode()).isEqualTo(ErrorCode.CONFLICT));
        verify(ledger, never()).giveBack(any(), any(), any());
        verify(ledger).spend(MONTH, 900);
    }

    @Test
    @DisplayName("Erreur imprévue : la lettre est rendue")
    void givesBackAfterUnexpectedError() throws Exception {
        when(provider.writeLetter(any())).thenThrow(new IllegalStateException());
        assertThatThrownBy(this::write).isInstanceOf(IllegalStateException.class);
        verify(ledger).giveBack(eq(user), any(), eq(MONTH));
    }

    @Test
    @DisplayName("Propositions inconnues, identiques, en double, vides ou trop longues écartées")
    void keepsUsableSuggestions() throws Exception {
        when(provider.improveCv(any())).thenReturn(new Written<>(new CvReview(List.of(
                new Suggestion("a", " Nouveau ", "r"), new Suggestion("a", "Encore", "r"), new Suggestion("b", "Pareil", "r"),
                new Suggestion("c", "Beaucoup trop long", "r"), new Suggestion("d", " ", "r"),
                new Suggestion("z", "Inconnu", "r")), List.of("Conseil")), 5));
        var improved = service.improveCv(user, new CvRequest(NoticeLanguage.FR, List.of(part("a", "ancien"),
                part("b", "Pareil"), part("c", "x"), part("d", "y"))));
        assertThat(improved.suggestions()).containsExactly(new Suggestion("a", "Nouveau", "r"));
        assertThat(improved.advice()).containsExactly("Conseil");
    }

    @Test
    @DisplayName("L'avis n'est plus public : l'entretien se prépare avec le poste seul")
    void preparesInterviewAfterNoticeEnds() throws Exception {
        when(notices.get(noticeId)).thenThrow(ApiException.notFound("Avis introuvable"));
        when(provider.askQuestions(any())).thenReturn(new Written<>(List.of(new Question("Q", "I")), 5));
        service.startInterview(user, new InterviewRequest(noticeId, " Caissière ", NoticeLanguage.FR, null));
        verify(provider).askQuestions(new Interview("Caissière", "", "", NoticeLanguage.FR, ""));
    }

    @Test
    @DisplayName("Commentaires sans question connue ou en double écartés, les autres dans l'ordre")
    void keepsUsableComments() throws Exception {
        Comment first = new Comment(1, "", "", "a");
        Comment second = new Comment(2, "", "", "b");
        when(provider.reviewAnswers(any(), any())).thenReturn(new Written<>(new InterviewReview("Bien", List.of(second,
                new Comment(3, "", "", ""), first, new Comment(2, "", "", "c"), new Comment(0, "", "", "")), List.of()), 5));
        var review = service.reviewInterview(user, new InterviewReviewRequest(
                new InterviewRequest(null, "Caissière", NoticeLanguage.FR, ""),
                List.of(new InterviewReviewRequest.Answer("Q1", "R"), new InterviewReviewRequest.Answer("Q2", ""))));
        assertThat(review.comments()).containsExactly(first, second);
    }

    private static CvRequest.Part part(String id, String text) {
        return new CvRequest.Part(id, "Texte", text, 10);
    }

    @Test
    @DisplayName("Sans prestataire, l'aide est fermée ; un code inconnu empêche le démarrage")
    void checksProvider() {
        service = service("");
        assertThat(service.status(user).open()).isFalse();
        assertThatThrownBy(this::write).isInstanceOfSatisfying(ApiException.class,
                ex -> assertThat(ex.getCode()).isEqualTo(ErrorCode.SERVICE_UNAVAILABLE));
        assertThatThrownBy(() -> service("inconnu")).hasMessageContaining("JOBKIBAR_AI_PROVIDER");
    }
}
