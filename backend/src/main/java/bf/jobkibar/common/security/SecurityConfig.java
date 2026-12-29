package bf.jobkibar.common.security;

import jakarta.servlet.DispatcherType;
import java.util.Map;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.DefaultOAuth2AuthenticatedPrincipal;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.oauth2.server.resource.introspection.BadOpaqueTokenException;
import org.springframework.security.oauth2.server.resource.introspection.OpaqueTokenIntrospector;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    /** Revendication du jeton qui porte les rôles. */
    public static final String ROLES_CLAIM = "roles";

    private static final int BCRYPT_STRENGTH = 12;

    /**
     * Routes ouvertes à tous. Elles ignorent l'en-tête Authorization : un jeton expiré conservé
     * par le client ne doit bloquer ni la consultation publique, ni une nouvelle connexion.
     */
    @Bean
    @Order(1)
    public SecurityFilterChain publicChain(HttpSecurity http) throws Exception {
        return stateless(http)
                .securityMatcher("/api/v1/health", "/api/v1/auth/**", "/api/v1/public/**", "/premium", "/premium/**",
                        "/actuator/health", "/v3/api-docs", "/v3/api-docs/**", "/swagger-ui.html", "/swagger-ui/**")
                .authorizeHttpRequests(requests -> requests.anyRequest().permitAll())
                .build();
    }

    /**
     * Dépôt d'offres par le collecteur externe, avec sa propre clé. Cette clé n'est pas un compte : elle n'ouvre
     * aucune autre route, et le jeton d'un administrateur n'ouvre pas celles-ci.
     */
    @Bean
    @Order(2)
    public SecurityFilterChain collectionChain(HttpSecurity http, SecurityErrorHandler errorHandler,
            CollectorProperties collector) throws Exception {
        return stateless(http)
                .securityMatcher("/api/v1/collection/**")
                .authorizeHttpRequests(requests -> requests.anyRequest().authenticated())
                .oauth2ResourceServer(server -> server
                        .opaqueToken(token -> token.introspector(collectorKey(collector)))
                        .authenticationEntryPoint(errorHandler)
                        .accessDeniedHandler(errorHandler))
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint(errorHandler)
                        .accessDeniedHandler(errorHandler))
                .build();
    }

    /**
     * Tout le reste exige un jeton ; l'espace d'administration exige en plus un rôle administratif. Un compte dont le
     * mot de passe est provisoire n'a aucun rôle dans son jeton : il ne peut que changer ce mot de passe.
     */
    @Bean
    @Order(3)
    public SecurityFilterChain protectedChain(HttpSecurity http, SecurityErrorHandler errorHandler) throws Exception {
        return stateless(http)
                .authorizeHttpRequests(requests -> requests
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers("/api/v1/admin/**")
                        .hasAnyRole(Roles.SUPER_ADMIN, Roles.ADMIN_RECRUITMENT, Roles.ADMIN_COMMERCIAL)
                        .anyRequest().authenticated())
                .oauth2ResourceServer(server -> server
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter()))
                        .authenticationEntryPoint(errorHandler)
                        .accessDeniedHandler(errorHandler))
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint(errorHandler)
                        .accessDeniedHandler(errorHandler))
                .build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(BCRYPT_STRENGTH);
    }

    /** API sans session ni cookie : la protection CSRF, liée aux cookies, est sans objet. */
    private static HttpSecurity stateless(HttpSecurity http) throws Exception {
        return http
                .csrf(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .requestCache(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS));
    }

    private static OpaqueTokenIntrospector collectorKey(CollectorProperties collector) {
        return key -> {
            if (!collector.accepts(key)) {
                throw new BadOpaqueTokenException("Clé de collecte refusée");
            }
            return new DefaultOAuth2AuthenticatedPrincipal(
                    "collector", Map.of("sub", "collector"), AuthorityUtils.NO_AUTHORITIES);
        };
    }

    private static JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtGrantedAuthoritiesConverter authorities = new JwtGrantedAuthoritiesConverter();
        authorities.setAuthoritiesClaimName(ROLES_CLAIM);
        authorities.setAuthorityPrefix("ROLE_");
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(authorities);
        return converter;
    }
}
