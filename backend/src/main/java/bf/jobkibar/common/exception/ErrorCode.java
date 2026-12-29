package bf.jobkibar.common.exception;

import org.springframework.http.HttpStatus;

/** Codes stables destinés aux applications clientes. Le libellé français accompagne chaque réponse. */
public enum ErrorCode {

    VALIDATION_FAILED(HttpStatus.BAD_REQUEST, "Les données envoyées sont invalides."),
    MALFORMED_REQUEST(HttpStatus.BAD_REQUEST, "La requête est mal formée."),
    INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED, "Adresse e-mail ou mot de passe incorrect."),
    INVALID_REFRESH_TOKEN(HttpStatus.UNAUTHORIZED, "La session a expiré. Veuillez vous reconnecter."),
    UNAUTHENTICATED(HttpStatus.UNAUTHORIZED, "Authentification requise, ou jeton invalide ou expiré."),
    ACCESS_DENIED(HttpStatus.FORBIDDEN, "Vous n'avez pas les droits nécessaires pour cette action."),
    PREMIUM_REQUIRED(HttpStatus.FORBIDDEN, "Cette fonction est réservée aux abonnés Premium."),
    NOT_FOUND(HttpStatus.NOT_FOUND, "La ressource demandée est introuvable."),
    METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED, "Cette méthode HTTP n'est pas autorisée ici."),
    NOT_ACCEPTABLE(HttpStatus.NOT_ACCEPTABLE, "Le format de réponse demandé n'est pas disponible."),
    PAYLOAD_TOO_LARGE(HttpStatus.CONTENT_TOO_LARGE, "Le fichier est trop volumineux : 10 Mo au plus."),
    UNSUPPORTED_MEDIA_TYPE(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Le format envoyé n'est pas pris en charge."),
    CONFLICT(HttpStatus.CONFLICT, "Cette opération entre en conflit avec des données existantes."),
    TOO_MANY_REQUESTS(HttpStatus.TOO_MANY_REQUESTS, "Trop de requêtes. Veuillez réessayer plus tard."),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "Une erreur interne est survenue. Veuillez réessayer."),
    SERVICE_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "Ce service est momentanément indisponible.");

    private final HttpStatus status;
    private final String defaultMessage;

    ErrorCode(HttpStatus status, String defaultMessage) {
        this.status = status;
        this.defaultMessage = defaultMessage;
    }

    public HttpStatus status() {
        return status;
    }

    public String defaultMessage() {
        return defaultMessage;
    }
}
