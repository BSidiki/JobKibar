package bf.jobkibar.common.storage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import bf.jobkibar.common.exception.ApiException;
import bf.jobkibar.common.exception.ErrorCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class StoragePropertiesTest {

    private static final String ENDPOINT = "http://127.0.0.1:1";

    @Test
    @DisplayName("Sans stockage configuré, l'API démarre mais refuse les documents")
    void closedWhenEmpty() {
        StorageProperties empty = new StorageProperties(null, "", " ", "", null);
        assertThat(empty.isConfigured()).isFalse();
        assertUnavailable(new ObjectStorage(empty));
    }

    @Test
    void refusesPartialOrInvalidConfiguration() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new StorageProperties(ENDPOINT, "eu", "documents", "cle", ""))
                .withMessageContaining("JOBKIBAR_STORAGE_ENDPOINT");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new StorageProperties("s3.exemple.test", "eu", "documents", "cle", "secret"))
                .withMessageContaining("https://");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new StorageProperties(ENDPOINT, "", "documents", "cle", "secret"))
                .withMessageContaining("JOBKIBAR_STORAGE_REGION");
    }

    @Test
    void neverPrintsKeys() {
        assertThat(new StorageProperties(ENDPOINT, "eu", "documents", "cle-abc", "secret-xyz").toString())
                .doesNotContain("cle-abc", "secret-xyz");
    }

    @Test
    @DisplayName("Un fournisseur injoignable donne une erreur prévue, pas une erreur interne")
    void reportsUnreachableProvider() {
        ObjectStorage storage =
                new ObjectStorage(new StorageProperties(ENDPOINT, "eu", "documents", "cle", "secret"));
        assertUnavailable(storage);
        storage.close();
    }

    private static void assertUnavailable(ObjectStorage storage) {
        assertThatExceptionOfType(ApiException.class).isThrownBy(() -> storage.open("cle"))
                .satisfies(ex -> assertThat(ex.getCode()).isEqualTo(ErrorCode.SERVICE_UNAVAILABLE));
        assertThatExceptionOfType(ApiException.class)
                .isThrownBy(() -> storage.put("cle", "application/pdf", new byte[] {1}));
    }
}
