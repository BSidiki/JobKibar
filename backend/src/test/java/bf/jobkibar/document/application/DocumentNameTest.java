package bf.jobkibar.document.application;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class DocumentNameTest {

    @ParameterizedTest
    @CsvSource(textBlock = """
            Avis n°12.pdf, Avis n°12.pdf
            AVIS.PDF, AVIS.pdf
            C:\\Users\\nbs\\avis.pdf, avis.pdf
            ../../etc/passwd, passwd.pdf
            scan, scan.pdf
            .pdf, document.pdf
            , document.pdf
            """)
    void keepsOnlyTheName(String received, String expected) {
        assertThat(DocumentService.cleanName(received)).isEqualTo(expected);
    }

    @Test
    void removesInvisibleCharactersAndLimitsLength() {
        assertThat(DocumentService.cleanName("avis\r\n\u202Efdp.exe.pdf")).isEqualTo("avisfdp.exe.pdf");
        assertThat(DocumentService.cleanName("a".repeat(300) + ".pdf")).hasSize(200).endsWith("a.pdf");
    }
}
