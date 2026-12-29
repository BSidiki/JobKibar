package bf.jobkibar.identity.application;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Informations qu'un candidat donne sur lui-même. Une valeur vide ou absente efface la précédente.
 *
 * @param fullName nom et prénoms
 * @param phone    numéro international, sans espace
 */
public record CandidateProfileRequest(
        @Size(max = 100) String fullName,
        @Pattern(regexp = PHONE, message = PHONE_EXPECTED) String phone) {

    /** Vide, ou au format E.164. */
    static final String PHONE = "|\\+[1-9][0-9]{7,14}";
    static final String PHONE_EXPECTED = "Numéro international attendu, par exemple +22670123456.";

    /** Masque les données personnelles : un record affiche sinon tous ses champs. */
    @Override
    public String toString() {
        return "CandidateProfileRequest[]";
    }
}
