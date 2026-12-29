package bf.jobkibar.identity.application;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record VerificationRequest(@NotBlank @Size(max = 20) String code) {

    /** Masque le code : un record affiche sinon tous ses champs. */
    @Override
    public String toString() {
        return "VerificationRequest[]";
    }
}
