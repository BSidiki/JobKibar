package bf.jobkibar.identity.application;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** @param password mot de passe actuel : un téléphone laissé ouvert ne suffit pas à supprimer le compte */
public record AccountDeletionRequest(@NotBlank @Size(max = 200) String password) {

    @Override
    public String toString() {
        return "AccountDeletionRequest[]";
    }
}
