package bf.jobkibar.identity.application;

import jakarta.validation.constraints.Size;

/** @param fullName prénom affiché dans l'application ; vide ou absent pour l'effacer */
public record CandidateNameRequest(@Size(max = 60) String fullName) {
}
