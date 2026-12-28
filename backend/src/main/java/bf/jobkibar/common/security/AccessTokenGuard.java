package bf.jobkibar.common.security;

import java.util.UUID;

/** Indique si un jeton d'accès, encore valide par sa signature et sa date, n'a pas été retiré depuis. */
public interface AccessTokenGuard {

    boolean isCurrent(UUID accountId, int tokenVersion);
}
