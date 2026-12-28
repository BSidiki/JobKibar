# API REST

Base locale : `http://localhost:8080`. La description exhaustive des champs est dans Swagger
(`/swagger-ui.html`, en développement).

## Endpoints

| Méthode | Chemin | Accès |
|---|---|---|
| GET | `/api/v1/health` | Public |
| POST | `/api/v1/auth/login` | Public |
| POST | `/api/v1/auth/refresh` | Public, avec un jeton de renouvellement |
| GET | `/api/v1/public/countries` | Public |
| GET | `/api/v1/public/categories` | Public |
| GET | `/api/v1/admin/countries`, `/{id}` | SUPER_ADMIN, ADMIN_RECRUITMENT |
| POST, PUT | `/api/v1/admin/countries`, `/{id}` | SUPER_ADMIN |
| GET, POST, PUT | `/api/v1/admin/categories`, `/{id}` | SUPER_ADMIN, ADMIN_RECRUITMENT |
| GET, POST, PUT | `/api/v1/admin/organizations`, `/{id}` | SUPER_ADMIN, ADMIN_RECRUITMENT |
| GET, POST, PUT | `/api/v1/admin/sources`, `/{id}` | SUPER_ADMIN, ADMIN_RECRUITMENT |

Il n'y a pas de suppression : envoyer `"active": false` avec PUT. Les listes publiques ne montrent que les éléments
actifs. PUT remplace tous les champs modifiables ; le code d'un pays ou d'une catégorie ne change jamais.

`GET /api/v1/health` répond 200 avec `{"status": "UP"}`, ou 503 si un composant, dont la base, est indisponible.

## Authentification

```http
POST /api/v1/auth/login
Content-Type: application/json

{"email": "admin@exemple.test", "password": "..."}
```

```json
{
  "accessToken": "eyJ...",
  "refreshToken": "q3V...",
  "tokenType": "Bearer",
  "expiresIn": 900,
  "refreshExpiresIn": 604800,
  "user": {"email": "admin@exemple.test", "fullName": "Super administrateur", "roles": ["SUPER_ADMIN"]}
}
```

Envoyer ensuite `Authorization: Bearer <accessToken>`.

Pour renouveler, envoyer `{"refreshToken": "q3V..."}` à `/api/v1/auth/refresh` et remplacer **les deux** jetons.
Un jeton de renouvellement ne sert qu'une fois : le présenter de nouveau ferme la session. Le client ne doit donc
jamais lancer deux renouvellements en parallèle.

## Pagination, tri et filtres

| Paramètre | Rôle |
|---|---|
| `page` | Numéro de page, à partir de 0 |
| `size` | Taille, 20 par défaut, 100 au maximum |
| `sort` | Champ et sens, par exemple `sort=nameFr,desc` |
| `q` | Fragment du nom ou du sigle (organismes), du nom (sources), sans tenir compte de la casse |
| `countryId`, `active` | Filtres des organismes et des sources |
| `organizationId` | Filtre des sources |

```json
{"content": [], "page": 0, "size": 20, "totalElements": 0, "totalPages": 0}
```

## Erreurs

Format `application/problem+json` (RFC 9457) :

```json
{
  "type": "about:blank",
  "title": "Bad Request",
  "status": 400,
  "detail": "Les données envoyées sont invalides.",
  "instance": "/api/v1/admin/categories",
  "code": "VALIDATION_FAILED",
  "timestamp": "2026-12-28T15:00:00Z",
  "errors": [{"field": "nameFr", "code": "NotBlank", "message": "ne doit pas être vide"}]
}
```

`detail` et `message` s'affichent tels quels en français. Pour une logique ou une traduction côté client, s'appuyer
sur `code`, qui est stable.

| HTTP | `code` | Cause |
|---|---|---|
| 400 | `VALIDATION_FAILED` | Champ, tri ou référence invalide ; voir `errors` |
| 400 | `MALFORMED_REQUEST` | JSON illisible ou identifiant mal formé |
| 401 | `INVALID_CREDENTIALS` | E-mail ou mot de passe incorrect, ou compte désactivé |
| 401 | `INVALID_REFRESH_TOKEN` | Renouvellement refusé : se reconnecter |
| 401 | `UNAUTHENTICATED` | Jeton d'accès absent, invalide ou expiré |
| 403 | `ACCESS_DENIED` | Rôle insuffisant |
| 404 | `NOT_FOUND` | Ressource ou route introuvable |
| 405, 406, 415 | `METHOD_NOT_ALLOWED`, `NOT_ACCEPTABLE`, `UNSUPPORTED_MEDIA_TYPE` | Requête incompatible |
| 409 | `CONFLICT` | Doublon ou contrainte d'intégrité |
| 500 | `INTERNAL_ERROR` | Erreur interne, détaillée uniquement dans les journaux |
