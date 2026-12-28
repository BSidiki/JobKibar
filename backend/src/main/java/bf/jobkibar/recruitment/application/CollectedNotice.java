package bf.jobkibar.recruitment.application;

import java.util.UUID;

/** @param created faux si l'offre était déjà connue : rien n'a alors été enregistré */
public record CollectedNotice(UUID id, String title, boolean created) {
}
