package bf.jobkibar.recruitment.application;

import bf.jobkibar.recruitment.domain.RecruitmentNotice;
import java.util.Collection;
import java.util.Map;
import java.util.UUID;

/** Fourni par le module {@code translation}, dont celui-ci ne dépend pas. */
public interface VerifiedTranslations {

    /** Par identifiant d'avis. Un avis sans traduction relue et à jour n'y figure pas. */
    Map<UUID, VerifiedTranslation> of(Collection<RecruitmentNotice> notices);
}
