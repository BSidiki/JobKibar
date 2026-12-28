package bf.jobkibar.common.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import org.springframework.context.annotation.Configuration;

@Configuration
@OpenAPIDefinition(info = @Info(
        title = "JobKibar API",
        version = "v1",
        description = "Avis de recrutement de l'espace AES : Burkina Faso, Mali et Niger."))
@SecurityScheme(
        name = OpenApiConfig.BEARER,
        type = SecuritySchemeType.HTTP,
        scheme = "bearer",
        bearerFormat = "JWT")
@SecurityScheme(
        name = OpenApiConfig.COLLECTOR_KEY,
        type = SecuritySchemeType.HTTP,
        scheme = "bearer",
        description = "Valeur de JOBKIBAR_COLLECTOR_KEY")
public class OpenApiConfig {

    public static final String BEARER = "bearerAuth";
    public static final String COLLECTOR_KEY = "collectorKey";
}
