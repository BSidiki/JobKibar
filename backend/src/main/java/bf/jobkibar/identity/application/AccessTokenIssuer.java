package bf.jobkibar.identity.application;

import bf.jobkibar.common.security.JwtConfig;
import bf.jobkibar.common.security.JwtProperties;
import bf.jobkibar.common.security.SecurityConfig;
import bf.jobkibar.identity.domain.AppUser;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;

/**
 * Produit le JWT d'accès : identifiant du compte et rôles, sans autre donnée personnelle. Tant que le mot de passe est
 * provisoire, le jeton ne porte aucun rôle : il n'ouvre que le changement de mot de passe.
 */
@Component
class AccessTokenIssuer {

    private final JwtEncoder encoder;
    private final JwtProperties properties;

    AccessTokenIssuer(JwtEncoder encoder, JwtProperties properties) {
        this.encoder = encoder;
        this.properties = properties;
    }

    String issue(AppUser user, Instant now) {
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .id(UUID.randomUUID().toString())
                .issuer(properties.issuer())
                .subject(user.getId().toString())
                .issuedAt(now)
                .expiresAt(now.plus(properties.accessTokenTtl()))
                .claim(JwtConfig.VERSION_CLAIM, user.getTokenVersion())
                .claim(SecurityConfig.ROLES_CLAIM, user.mustChangePassword() ? List.of() : user.getRoleCodes())
                .build();
        JwsHeader header = JwsHeader.with(JwtConfig.ALGORITHM).build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }
}
