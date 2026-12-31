# API REST

Base locale : `http://localhost:8080`. La description exhaustive des champs est dans Swagger
(`/swagger-ui.html`, en développement).

## Endpoints

| Méthode | Chemin | Accès |
|---|---|---|
| GET | `/api/v1/health` | Public |
| POST | `/api/v1/auth/login` | Public |
| POST | `/api/v1/auth/refresh` | Public, avec un jeton de renouvellement |
| POST | `/api/v1/auth/logout` | Public, avec un jeton de renouvellement |
| POST | `/api/v1/auth/candidate/register`, `/login` | Public : compte candidat |
| POST | `/api/v1/auth/candidate/password-reset/request`, `/password-reset` | Public : mot de passe oublié |
| POST | `/api/v1/candidate/account/email-verification/request`, `/email-verification` | Candidat |
| PUT | `/api/v1/candidate/account/profile` | Candidat |
| POST | `/api/v1/candidate/account/deletion` | Candidat |
| GET | `/api/v1/candidate/favorites`, `/ids` | Candidat |
| PUT, DELETE | `/api/v1/candidate/favorites/{noticeId}` | Candidat |
| GET | `/api/v1/candidate/favorites/organizations` | Candidat |
| PUT, DELETE | `/api/v1/candidate/favorites/organizations/{organizationId}` | Candidat |
| GET | `/api/v1/candidate/notifications` | Candidat |
| POST | `/api/v1/candidate/notifications/seen` | Candidat |
| GET, PUT | `/api/v1/candidate/notifications/settings` | Candidat |
| GET, POST | `/api/v1/candidate/saved-searches` | Candidat |
| PUT, DELETE | `/api/v1/candidate/saved-searches/{id}` | Candidat |
| GET | `/api/v1/candidate/applications` | Candidat |
| PUT, DELETE | `/api/v1/candidate/applications/{noticeId}` | Candidat ; `PUT` pour un abonné Premium |
| GET | `/api/v1/public/assistance` | Public ; `{"letters": true, "cv": true, "interviews": true}` si l'aide à la rédaction est configurée |
| GET | `/api/v1/candidate/assistance` | Candidat ; aide ouverte ou non, accord, utilisations du mois |
| PUT, DELETE | `/api/v1/candidate/assistance/consent` | Candidat ; donner ou retirer son accord |
| POST | `/api/v1/candidate/assistance/letters` | Abonné Premium ayant donné son accord |
| POST | `/api/v1/candidate/assistance/cv` | Abonné Premium ayant donné son accord ; propositions pour son CV |
| POST | `/api/v1/candidate/assistance/interviews` | Abonné Premium ayant donné son accord ; questions d'un entretien simulé |
| POST | `/api/v1/candidate/assistance/interviews/review` | Abonné Premium ayant donné son accord ; bilan de ses réponses |
| GET | `/api/v1/candidate/interview-guides?language=fr` | Candidat ; contenu des fiches de métier pour un abonné Premium |
| GET | `/api/v1/candidate/premium` | Candidat |
| POST | `/api/v1/candidate/premium/payments` | Candidat |
| POST | `/api/v1/candidate/premium/deposits`, `/{reference}/declaration` | Candidat : dépôt direct |
| GET | `/api/v1/candidate/premium/payments` | Candidat : ses paiements |
| GET | `/api/v1/candidate/premium/payments/{reference}` | Candidat : ses paiements |
| GET | `/api/v1/public/premium/plans` | Public : formules en vente |
| GET | `/api/v1/public/premium/payment-methods` | Public |
| GET | `/api/v1/public/premium/deposits` | Public : opérateurs et pays du dépôt direct, sans les numéros |
| POST | `/api/v1/public/payments/notifications/{provider}` | Prestataire de paiement |
| GET, POST | `/api/v1/public/alerts/unsubscribe` | Public : lien d'arrêt reçu par e-mail |
| POST | `/api/v1/account/password` | Toute personne connectée |
| GET | `/api/v1/public/countries` | Public |
| GET | `/api/v1/public/categories` | Public |
| GET | `/api/v1/public/organizations` | Public |
| GET | `/api/v1/public/notices`, `/{id}` | Public : avis publiés et encore ouverts |
| GET | `/api/v1/public/notices/{id}/documents/{documentId}` | Public : PDF d'un avis publié et encore ouvert |
| GET | `/api/v1/public/campaigns` | Public : publicités à afficher sans compte |
| GET | `/api/v1/candidate/campaigns` | Candidat : publicités à afficher, aucune pour un abonné Premium |
| GET | `/api/v1/public/campaigns/{id}/images/{imageId}` | Public : image d'une campagne en cours |
| POST | `/api/v1/public/campaigns/{id}/views`, `/clicks` | Public : compter un affichage ou un clic |
| POST | `/api/v1/public/notices/{id}/reports` | Public : signaler une information incorrecte |
| GET | `/api/v1/admin/countries`, `/{id}` | SUPER_ADMIN, ADMIN_RECRUITMENT |
| POST, PUT | `/api/v1/admin/countries`, `/{id}` | SUPER_ADMIN |
| GET, POST, PUT | `/api/v1/admin/categories`, `/{id}` | SUPER_ADMIN, ADMIN_RECRUITMENT |
| GET, POST, PUT | `/api/v1/admin/organizations`, `/{id}` | SUPER_ADMIN, ADMIN_RECRUITMENT |
| GET, POST, PUT | `/api/v1/admin/sources`, `/{id}` | SUPER_ADMIN, ADMIN_RECRUITMENT |
| GET, POST, PUT | `/api/v1/admin/notices`, `/{id}` | SUPER_ADMIN, ADMIN_RECRUITMENT |
| GET | `/api/v1/admin/notices/counts` | SUPER_ADMIN, ADMIN_RECRUITMENT |
| POST | `/api/v1/admin/notices/{id}/transitions` | SUPER_ADMIN, ADMIN_RECRUITMENT |
| GET | `/api/v1/admin/notices/{id}/history` | SUPER_ADMIN, ADMIN_RECRUITMENT |
| GET | `/api/v1/admin/notices/duplicates` | SUPER_ADMIN, ADMIN_RECRUITMENT |
| POST | `/api/v1/admin/notices/duplicates/distinct` | SUPER_ADMIN, ADMIN_RECRUITMENT |
| GET | `/api/v1/admin/notices/{id}/duplicates` | SUPER_ADMIN, ADMIN_RECRUITMENT |
| GET, POST | `/api/v1/admin/notices/{id}/documents` | SUPER_ADMIN, ADMIN_RECRUITMENT |
| GET, DELETE | `/api/v1/admin/notices/{id}/documents/{documentId}` | SUPER_ADMIN, ADMIN_RECRUITMENT |
| GET, PUT | `/api/v1/admin/notices/{id}/translation` | SUPER_ADMIN, ADMIN_RECRUITMENT |
| GET | `/api/v1/admin/collection`, `/usage` | SUPER_ADMIN, ADMIN_RECRUITMENT |
| GET | `/api/v1/admin/collection/references` | SUPER_ADMIN, ADMIN_RECRUITMENT |
| POST | `/api/v1/admin/collection/notices` | SUPER_ADMIN, ADMIN_RECRUITMENT |
| GET | `/api/v1/admin/reports`, `/counts` | SUPER_ADMIN, ADMIN_RECRUITMENT |
| POST | `/api/v1/admin/reports/handling` | SUPER_ADMIN, ADMIN_RECRUITMENT |
| GET | `/api/v1/admin/candidates`, `/counts` | SUPER_ADMIN |
| POST | `/api/v1/admin/candidates/{id}/suspend`, `/reactivate` | SUPER_ADMIN |
| GET, PUT | `/api/v1/admin/settings` | SUPER_ADMIN |
| GET, POST, PUT | `/api/v1/admin/users`, `/{id}` | SUPER_ADMIN |
| POST | `/api/v1/admin/users/{id}/deactivate`, `/reactivate`, `/reset-password` | SUPER_ADMIN |
| GET | `/api/v1/admin/users/{id}/history` | SUPER_ADMIN |
| GET, POST, PUT | `/api/v1/admin/premium/plans`, `/{id}` | SUPER_ADMIN, ADMIN_COMMERCIAL |
| GET | `/api/v1/admin/premium/subscriptions` | SUPER_ADMIN, ADMIN_COMMERCIAL |
| GET | `/api/v1/admin/premium/deposits`, `/{id}/proof` | SUPER_ADMIN, ADMIN_COMMERCIAL |
| POST | `/api/v1/admin/premium/deposits/{id}/validation`, `/refusal` | SUPER_ADMIN, ADMIN_COMMERCIAL |
| GET | `/api/v1/admin/premium/deposit-accounts` | SUPER_ADMIN, ADMIN_COMMERCIAL |
| POST, PUT | `/api/v1/admin/premium/deposit-accounts`, `/{id}` | SUPER_ADMIN |
| GET | `/api/v1/admin/payments`, `/export` | SUPER_ADMIN, ADMIN_COMMERCIAL |
| GET | `/api/v1/admin/commercial` | SUPER_ADMIN, ADMIN_COMMERCIAL |
| GET, POST, PUT | `/api/v1/admin/advertisers`, `/{id}` | SUPER_ADMIN, ADMIN_COMMERCIAL |
| GET, POST, PUT | `/api/v1/admin/campaigns`, `/{id}` | SUPER_ADMIN, ADMIN_COMMERCIAL |
| POST | `/api/v1/admin/campaigns/{id}/activation` | SUPER_ADMIN, ADMIN_COMMERCIAL |
| GET, POST, DELETE | `/api/v1/admin/campaigns/{id}/image` | SUPER_ADMIN, ADMIN_COMMERCIAL |
| GET | `/api/v1/admin/campaigns/{id}/days` | SUPER_ADMIN, ADMIN_COMMERCIAL |
| GET | `/api/v1/admin/audit-log` | SUPER_ADMIN |
| GET | `/api/v1/admin/dashboard` | Les trois rôles administratifs |
| GET | `/api/v1/collection/sources` | Clé du collecteur seulement |
| POST | `/api/v1/collection/notices` | Clé du collecteur seulement |

Il n'y a pas de suppression des référentiels : envoyer `"active": false` avec PUT. Les listes publiques ne montrent que les éléments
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
  "user": {
    "id": "...",
    "email": "admin@exemple.test",
    "fullName": "Super administrateur",
    "roles": ["SUPER_ADMIN"],
    "mustChangePassword": false,
    "emailVerified": false
  }
}
```

Envoyer ensuite `Authorization: Bearer <accessToken>`.

Après 5 échecs sur un même compte, ou 20 au total, depuis une même adresse IP, la réponse est 429 pendant 15 minutes au
plus, même avec le bon mot de passe. `Retry-After` donne l'attente en secondes.

Pour renouveler, envoyer `{"refreshToken": "q3V..."}` à `/api/v1/auth/refresh` et remplacer **les deux** jetons.
Un jeton de renouvellement ne sert qu'une fois : le présenter de nouveau ferme la session. Le client ne doit donc
jamais lancer deux renouvellements en parallèle.

Pour se déconnecter, envoyer `{"refreshToken": "q3V..."}` à `/api/v1/auth/logout` (réponse 204). Toute la session est
révoquée ; le dernier jeton d'accès reste valable jusqu'à son expiration, 15 minutes au plus par défaut.

### Changer son mot de passe

`POST /api/v1/account/password` avec `{"currentPassword": "...", "newPassword": "..."}` : 12 caractères au moins, 72 octets
au plus, différent de l'actuel (8 caractères au moins pour un candidat). La réponse a le format de la connexion : remplacer **les deux** jetons, car tous les
précédents sont retirés et les autres sessions fermées. Un mot de passe actuel incorrect donne 400 sur le champ
`currentPassword`, et compte dans la limite des échecs de connexion.

Si `mustChangePassword` vaut `true`, le mot de passe est provisoire : les jetons n'ouvrent que cette route, et
l'administration répond 403.

## Comptes candidats

`POST /api/v1/auth/candidate/register` reçoit `{"email": "...", "password": "...", "termsVersion": "..."}`. `termsVersion`
désigne le texte des conditions accepté ; il est obligatoire et conservé avec la date.
`POST /api/v1/auth/candidate/login` reçoit `{"email": "...", "password": "..."}` ou `{"phone": "+22670123456", "password": "..."}`.
Les deux répondent comme la connexion d'un administrateur, avec `"roles": ["CANDIDATE"]`. Renouvellement, déconnexion et
changement de mot de passe utilisent les mêmes routes que les administrateurs.

`fullName` (100 caractères au plus) et `phone` (numéro international sans espace) sont facultatifs : acceptés à
l'inscription, remplacés ensemble par `PUT /api/v1/candidate/account/profile` avec
`{"fullName": "Awa OUEDRAOGO", "phone": "+22670123456"}` (204). Une valeur vide ou absente efface la précédente.

Un téléphone n'est **pas vérifié**, faute de service SMS. Plusieurs comptes peuvent donc le porter, et c'est le mot de passe qui
désigne le bon, parmi 3 comptes au plus : d'abord ceux dont l'e-mail est vérifié, puis les plus anciens. Un code de mot de passe
oublié part toujours par e-mail.

- Mot de passe : 8 caractères au moins, 72 octets au plus. Un refus porte le code `PasswordPolicy` dans `errors`.
- 409 si l'adresse a déjà un compte candidat. Un compte administrateur avec la même adresse est sans rapport.
- 429 après 30 inscriptions en une heure, 5 échecs de connexion sur un compte ou 100 au total depuis la même adresse IP.
- `user.emailVerified` dit si l'adresse a été confirmée par un code. Elle ne l'est pas à l'inscription.
- Si la réponse d'un renouvellement s'est perdue, renvoyer le même jeton : il est repris tant que son successeur n'a pas
  servi. Cette tolérance ne vaut que pour les candidats.

### Codes reçus par e-mail

| Étape | Route | Corps |
|---|---|---|
| Vérifier l'adresse : demander | `POST /api/v1/candidate/account/email-verification/request` | `{"language": "fr"}` |
| Vérifier l'adresse : confirmer | `POST /api/v1/candidate/account/email-verification` | `{"code": "123456"}` |
| Mot de passe oublié : demander | `POST /api/v1/auth/candidate/password-reset/request` | `{"email": "...", "language": "fr"}` |
| Mot de passe oublié : remplacer | `POST /api/v1/auth/candidate/password-reset` | `{"email": "...", "code": "...", "newPassword": "..."}` |

Toutes répondent 204, sauf la dernière : elle ferme les autres sessions et renvoie des jetons, comme une connexion.
`language` vaut `fr` (par défaut) ou `en`.

- Un code a 6 chiffres, vaut 15 minutes, ne sert qu'une fois et supporte 5 erreurs. Un nouveau code remplace l'ancien.
- Code faux, expiré ou épuisé, ou adresse sans compte : 400 avec le code `InvalidCode` sur le champ `code`.
- Un code par minute et 5 par 24 heures, pour chaque compte et chaque usage. Au-delà, la vérification répond 429 ; le mot de
  passe oublié répond 204 sans rien envoyer, comme pour une adresse sans compte.
- 429 après 20 demandes en une heure depuis la même adresse IP. 409 si l'adresse est déjà vérifiée.
- 503 si le serveur n'envoie pas d'e-mails ou si l'envoi a échoué ; réessayer est alors permis aussitôt.

### Supprimer son compte

`POST /api/v1/candidate/account/deletion` avec `{"password": "..."}` efface aussitôt le compte, ses sessions, ses favoris et ses recherches.
Réponse 204, ou 400 avec le code `WrongPassword`.

### Favoris

`PUT` et `DELETE /api/v1/candidate/favorites/{noticeId}` répondent 204, y compris si l'avis est déjà favori ou déjà retiré.
Seul un avis publié et ouvert peut être ajouté (404 sinon), dans la limite de 200 (409).

`GET /api/v1/candidate/favorites/ids` renvoie `{"noticeIds": ["..."], "organizationIds": ["..."]}`, pour marquer les cœurs.
`GET /api/v1/candidate/favorites` est paginé, du plus récemment ajouté au plus ancien :

```json
{"noticeId": "...", "addedAt": "2026-12-29T13:00:00Z", "availability": "OUVERT", "notice": {"title": "..."}}
```

`availability` vaut `OUVERT`, `EXPIRE` (résumé seulement : la fiche n'est plus servie) ou `RETIRE` (`notice` est `null`).

Les organismes se suivent de la même façon sous `/organizations`, dans la limite de 50 (409).

### Suivi des candidatures

`GET /api/v1/candidate/applications` renvoie toutes les candidatures, de la plus récemment modifiée à la plus ancienne. `editable` est
vrai pendant un abonnement Premium, et `open` tant que la fiche de l'avis peut s'ouvrir :

```json
{"editable": true, "applications": [{"noticeId": "...", "title": "...", "organizationName": "...", "open": true,
 "deadline": "2026-12-28", "categoryCode": "SANTE_SOCIAL", "status": "ENTRETIEN", "sentOn": "2026-12-20", "interviewOn": "2027-01-08",
 "interviewTime": "09:30", "interviewPlace": "Siège, salle 2", "answeredOn": null, "note": null,
 "replies": [{"kind": "CONVOCATION", "receivedOn": "2026-12-29", "message": "Apporter l'original du diplôme."}]}]}
```

`deadline` et `categoryCode` suivent l'avis, et valent `null` s'il a été retiré.

`PUT .../{noticeId}` avec `{"status": "ENVOYEE", "date": "2026-12-20", "note": null}` commence le suivi ou change son étape :
`A_ENVOYER` (sans date), `ENVOYEE`, `ENTRETIEN`, `ACCEPTEE` ou `REFUSEE`. Facultatifs :

- `interviewTime` (`HH:mm`) et `interviewPlace` (300 caractères), pour l'étape `ENTRETIEN` ;
- `replies`, toutes les réponses reçues (20 au plus). Absent, celles déjà notées restent. `kind` vaut `ACCUSE_RECEPTION`,
  `DEMANDE_PIECES`, `CONVOCATION`, `ACCEPTATION`, `REFUS` ou `AUTRE` ; `message` est facultatif.

Réponse 204, ou :

- 403, code `PREMIUM_REQUIRED`, sans abonnement en cours ;
- 400 si la date manque, ou si elle est future pour une autre étape que `ENTRETIEN` ;
- 404 si l'avis n'est pas public et n'était pas encore suivi, 409 au-delà de 300 candidatures.

`DELETE` répond toujours 204.

### Aide à la rédaction

`GET /api/v1/candidate/assistance` :

```json
{"open": true, "consent": false, "recipientFr": "…", "recipientEn": "…", "letterLimit": 10, "lettersUsed": 0,
 "cvLimit": 5, "cvUsed": 0, "interviewLimit": 3, "interviewsUsed": 0, "interviewReviewLimit": 6, "interviewReviewsUsed": 0}
```

- `open` est faux si aucun prestataire n'est configuré ou si la dépense du mois est atteinte.
- `recipientFr` et `recipientEn` nomment qui reçoit les textes : à montrer avant de demander l'accord.
- `PUT …/consent` reçoit `{"textVersion": "2026-12-31-2"}`, la version du texte montré. Un accord donné sur une version plus
  ancienne, qui ne parlait pas des entretiens, est à redemander. L'accord vaut pour le prestataire actuel : en
  changer en demande un nouveau.

`POST /api/v1/candidate/assistance/letters` peut prendre deux minutes et demie :

```json
{"noticeId": "…", "language": "FR", "style": "CLASSIQUE", "cv": "Comptable\n…", "note": "Disponible tout de suite"}
```

`style` vaut `CLASSIQUE`, `MODERNE` ou `CONCIS`. `cv` (12 000 caractères au plus) est du texte dont le client a retiré le nom, les
coordonnées et les références ; `note` (600) est facultative. Réponse :

```json
{"subject": "…", "body": "Madame, Monsieur,\n\n…", "missing": ["Permis B"], "letterLimit": 10, "lettersUsed": 1}
```

`body` ne contient ni en-tête ni signature. `missing` liste ce que l'offre demande et que le parcours ne montre pas. Refus : 403
`PREMIUM_REQUIRED`, 404 si l'avis n'est pas public, 409 sans accord ou si le prestataire refuse la demande (la lettre est alors
comptée), 429 si la limite du mois est atteinte, 503 si l'aide est fermée ou en panne (la lettre n'est pas comptée).

`POST /api/v1/candidate/assistance/cv`, mêmes délais et mêmes refus, limite à part :

```json
{"language": "FR", "parts": [{"id": "t0", "label": "Tâches : Comptable, 2022", "text": "je faisait la saisi", "maxLength": 1000}]}
```

De 1 à 80 textes d'identifiants différents, 9 000 caractères au plus avec leurs descriptions ; un `text` vide demande une proposition à
partir du reste. Réponse :

```json
{"suggestions": [{"id": "t0", "text": "Saisie des factures", "reason": "…"}], "advice": ["…"], "limit": 5, "used": 1}
```

`suggestions` ne contient que les textes à changer, chacun une fois et dans sa longueur. `advice` dit ce que la personne peut compléter.

`POST /api/v1/candidate/assistance/interviews`, mêmes délais et mêmes refus (sauf 404), limite à part :

```json
{"noticeId": "…", "jobTitle": "Caissière", "language": "FR", "cv": "…"}
```

`noticeId` et `cv` sont facultatifs. Si l'avis n'est plus public, `jobTitle` sert seul : un entretien a souvent lieu après. Réponse :
`{"questions": [{"question": "…", "hint": "…"}], "limit": 3, "used": 1}`, huit questions au plus.

Le serveur ne garde rien : `POST …/interviews/review` renvoie donc l'entretien et les questions avec les réponses (1 500 caractères au
plus chacune ; vide pour une question passée, mais une au moins est remplie). Deux bilans par entretien permis dans le mois :

```json
{"interview": {"jobTitle": "Caissière", "language": "FR"}, "answers": [{"question": "…", "answer": "…"}]}
```

```json
{"summary": "…", "comments": [{"number": 1, "good": "…", "improve": "…", "example": "…"}], "oral": ["…"], "limit": 6, "used": 1}
```

`number` est la place de la question, à partir de 1. `good` et `improve` peuvent être vides.

### Fiches d'entretien

`GET /api/v1/candidate/interview-guides?language=fr` (ou `en`) renvoie la fiche `GENERAL`, puis une fiche par catégorie d'avis :

```json
[{"code": "GENERAL", "title": "Tous les métiers", "questionCount": 8, "locked": false,
  "sections": [{"title": "...", "items": ["..."]}], "questions": [{"question": "...", "advice": "...", "answer": "..."}]}]
```

Sans abonnement en cours, `locked` vaut `true` pour les fiches de métier : `sections` et `questions` sont vides.

### Notifications

`GET /api/v1/candidate/notifications` renvoie `{"unseen": 3, "notifications": [...]}`, de la plus récente à la plus ancienne. Chacune
porte `type`, `at`, `unseen` et, selon le type, ce qu'il faut pour écrire son texte :

| `type` | Sens | Champs |
|---|---|---|
| `NOUVELLE_OFFRE` | Offre d'une recherche suivie ou d'un organisme suivi | `notice`, et `search` ou `organization` |
| `NOUVELLES_OFFRES` | Trois offres ou plus le même jour | `count`, puis `search` ou `organization` |
| `DATE_LIMITE` | Favori à trois jours de sa fin, puis le dernier jour | `notice` |
| `CANDIDATURE_A_ENVOYER`, `ENTRETIEN_PROCHE` | Candidature suivie : trois jours avant, puis le dernier jour (Premium) | `application` |
| `OFFRE_CORRIGEE`, `DOSSIER_MODIFIE` | Favori corrigé, ou dont les PDF ont changé | `notice` |
| `PREMIUM_ACTIF`, `PREMIUM_BIENTOT_FINI`, `PREMIUM_FINI` | Abonnement | `premiumUntil` |
| `DEPOT_REFUSE` | Dépôt direct refusé ; le motif se lit sur la page web Premium | |
| `ADRESSE_A_VERIFIER` | Adresse e-mail non vérifiée | |

`POST .../seen` (204) remet `unseen` à zéro. Les réglages se lisent et s'enregistrent en entier :

```json
{"deadlineReminders": true, "noticeUpdates": true, "mutedTypes": ["STAGE"], "frequency": "IMMEDIATE"}
```

- `deadlineReminders` : rappels des favoris, des candidatures à envoyer et des entretiens. `noticeUpdates` : mises à jour des favoris.
- `mutedTypes` : types d'avis dont les nouveautés ne sont plus annoncées, ni dans l'application ni par e-mail.
- `frequency` : rythme des e-mails d'alerte, `IMMEDIATE`, `QUOTIDIENNE` ou `HEBDOMADAIRE`. `IMMEDIATE` suit l'abonnement :
  toutes les 4 heures au plus avec Premium, chaque jour sans.

### Recherches enregistrées et alertes

`POST /api/v1/candidate/saved-searches` :

```json
{"name": "Santé au Mali", "alertEnabled": true, "language": "fr", "q": "infirmier", "country": ["ML"], "category": [],
 "type": ["CDD"], "sector": [], "organizationId": null, "educationLevel": null, "locality": null}
```

- `name` (80 caractères au plus) et `alertEnabled` sont obligatoires, ainsi qu'au moins un critère (sinon 400, code
  `NoCriteria`). Les critères ont le sens de la [recherche publique](#avis-de-recrutement). Les dates n'en font pas partie.
- 10 recherches au plus par candidat, 30 pour un abonné Premium (409). Celles déjà enregistrées restent à la fin de l'abonnement. La réponse 201 et la liste paginée portent `id`, `createdAt` et, à la place de
  `organizationId`, l'organisme entier dans `organization`.
- `PUT .../{id}` reçoit `name`, `alertEnabled` et `language`, et ne change pas les critères. `DELETE` répond toujours 204.
- `language` (`fr` par défaut, ou `en`) est la langue de tous les e-mails d'alerte du candidat : le dernier envoi l'emporte.

Une alerte annonce les avis mis en ligne après son activation, en un seul e-mail pour toutes les recherches, au rythme choisi dans les
[réglages](#notifications), et seulement si l'adresse est vérifiée. L'e-mail cite 10 avis au plus par recherche et compte les autres.

`GET /api/v1/public/alerts/unsubscribe?key=...&lang=fr` affiche une page de confirmation ; le `POST` à la même adresse coupe toutes
les alertes de la personne, sans supprimer ses recherches. Les deux renvoient du HTML.

## Premium

`GET /api/v1/candidate/premium` répond `{"active": true, "until": "2027-01-28T15:00:00Z", "onSale": true}`. `onSale` vaut `false` si
aucune formule ne peut être achetée. Le client ne calcule jamais lui-même l'accès à partir de `until`.

`POST /api/v1/candidate/premium/payments` avec `{"planId": "...", "price": 500, "method": "ORANGE_MONEY"}`. `price` est le prix affiché ;
`method` vient de `GET /api/v1/public/premium/payment-methods`, liste vide si l'achat est fermé. Réponse 201 :

```json
{"reference": "JK-PAY-20261229-7Q4MZK2X", "checkoutUrl": "https://..."}
```

Envoyer la personne à `checkoutUrl`, puis suivre `GET .../payments/{reference}` : `status` vaut `EN_ATTENTE`, `CONFIRME`, `ECHOUE` ou
`EXPIRE`. Le retour sur le site ne prouve rien ; Premium s'ouvre quand le statut devient `CONFIRME`.
`GET .../payments` renvoie tous ses paiements, paginés, du plus récent au plus ancien. Chacun porte aussi `amount`, `currency`,
`method`, `planFr`, `planEn`, `createdAt`, et la période achetée, `startsAt` et `endsAt`, nulle tant que rien n'est confirmé.

- 404 si la formule n'est plus en vente, 409 si son prix a changé, 429 après 10 achats commencés en une heure.
- 503 si aucun prestataire n'est configuré, ou s'il ne répond pas : rien n'est débité.

`POST /api/v1/admin/premium/plans` et `PUT .../{id}` reçoivent `nameFr`, `nameEn`, `durationDays` (1 à 730), `price` (100 à 1 000 000 FCFA,
sans décimale) et `active`. Une formule ne se supprime pas : `"active": false` la retire de la vente.

### Dépôt direct

En attendant un prestataire, la personne dépose l'argent sur un numéro de JobKibar et un administrateur vérifie.

1. `GET /api/v1/public/premium/deposits` : `[{"accountId", "method", "countryCode", "countryFr", "countryEn"}]`, vide si aucun
   numéro n'est ouvert.
2. `POST /api/v1/candidate/premium/deposits` avec `planId`, `price` et `accountId`. La réponse 201 est un achat dont `deposit`
   porte `status`, `accountNumber`, `accountHolder`, `ussdCode`, `transactionId` et `refusalReason`.
   `ussdCode` contient déjà le montant ; `null` si l'opérateur n'a pas de code, comme Wave.
3. `POST .../deposits/{reference}/declaration`, en `multipart/form-data` : `senderPhone`, `transactionId` et `proof`,
   capture JPEG obligatoire de 900 Ko au plus.

`deposit.status` vaut `ATTENDU`, `A_VERIFIER`, `VALIDE` ou `REFUSE`. Après un refus, la même déclaration se renvoie corrigée,
5 envois en tout. 409 si la transaction est déjà déclarée ou validée, quels que soient l'opérateur, la casse et la ponctuation.

Pour l'administration :

- `GET /api/v1/admin/premium/deposits` : filtres `q` et `status`, les plus anciens à vérifier d'abord. Un dépôt annoncé mais
  pas encore déclaré n'y figure pas.
- `POST .../{id}/validation` (204) ouvre Premium. `POST .../{id}/refusal` avec `{"reason": "..."}` (204) prévient la personne.
  409 si le dépôt est déjà traité.
- `GET .../{id}/proof` : la capture, effacée dès la décision.
- `.../deposit-accounts` reçoit `countryCode`, `method`, `number`, `ussdCode`, `holderName` et `active`. `ussdCode` est
  facultatif, 45 caractères au plus, par exemple `*144*2*1*75000000*{montant}#` ; `{montant}` devient le prix de la formule. Il y
  a un seul numéro actif par pays et opérateur. Un numéro se retire avec `"active": false` ; il ne se supprime pas.

### Suivi commercial

`GET /api/v1/admin/commercial?from=2026-12-01&to=2026-12-31` compare une période à celle, de même durée, qui la précède. Jours
inclus, en UTC ; à défaut, du premier du mois à aujourd'hui ; 366 jours au plus, sans date future. La réponse ne contient que des
totaux : abonnés, paiements réussis, candidats, annonceurs actifs, campagnes en cours, affichages et clics, revenus par jour
(par mois au-delà de 31 jours), ventes par formule et par opérateur.

`revenue.premium` additionne les paiements confirmés. `revenue.campaigns` additionne les montants convenus des campagnes commencées
pendant la période : les annonceurs règlent hors de JobKibar, qui n'en encaisse rien.

- `GET .../payments` : filtres `q` (référence, nom, e-mail), `status`, `method`, `from`, `to`. `simulated` signale un paiement de
  développement, sans argent réel. Seul un dépôt direct se confirme à la main.
- `GET .../payments/export` : les mêmes filtres, en CSV, 10 000 lignes au plus, sans nom, e-mail ni téléphone.
- `GET .../premium/subscriptions` : filtres `q` et `state` (`ACTIF`, `A_VENIR`, `EN_ATTENTE`, `EXPIRE`, `NON_PAYE`).

Ces deux listes montrent le nom et l'adresse e-mail des acheteurs, et le téléphone des abonnés, vides si le compte est supprimé.

## Campagnes publicitaires

Un annonceur a un `name`, et des champs facultatifs : `contactName`, `contactPhone`, `contactEmail`, `kind` (`ENTREPRISE`,
`BANQUE`, `INSTITUTION`, `MINISTERE`, `ONG`) et `countryCode`. PUT remplace tout : un champ absent est effacé.


`GET /api/v1/public/campaigns?placement=LISTE&country=BF&country=ML` renvoie
`{"campaigns": [...], "networkAds": true}`, cinq campagnes au plus. `placement` vaut
`LISTE` ou `FICHE` ; sans `country`, tous les pays comptent. Un candidat connecté utilise `/api/v1/candidate/campaigns`, avec les mêmes
paramètres. Le client affiche toujours la mention « Publicité ». Si `networkAds` vaut `false` (publicités coupées dans les
paramètres, ou abonné Premium), il n'affiche pas non plus les annonces d'une régie comme AdMob.

`POST .../{id}/views` et `POST .../{id}/clicks` n'ont pas de corps. Réponse 204, ou 404 si la campagne n'est pas en cours.

`POST /api/v1/admin/campaigns` et `PUT .../{id}` :

```json
{
  "advertiserId": "...", "name": "Rentrée de janvier", "placement": "LISTE", "countries": ["BF", "ML"],
  "startDate": "2027-01-04", "endDate": "2027-01-31",
  "titleFr": "Devenez comptable en six mois", "textFr": "Cours du soir à Ouagadougou.",
  "titleEn": null, "textEn": null, "targetUrl": "https://exemple.test/", "price": 50000, "version": 0
}
```

- Titre de 60 caractères au plus, texte de 200, durée de 366 jours au plus. Le texte anglais se donne en entier ou pas du tout.
- La campagne créée est un brouillon. `POST .../{id}/activation` avec `{"active": true, "version": 1}` la met en diffusion, `false` la
  suspend. `version`, ignorée à la création, est celle de la dernière lecture : 409 si la campagne a changé depuis.
- `POST .../{id}/image` reçoit `file` et `version` en `multipart/form-data` : JPEG ou PNG de 500 Ko au plus, large de 600 à 2400 pixels,
  1,5 à 4 fois plus large que haute.
- La liste accepte `q`, `advertiserId` et `state`. Tris : `name`, `startDate`, `endDate`, `createdAt`.

## Comptes administrateurs

```http
POST /api/v1/admin/users

{"email": "awa@exemple.test", "fullName": "Awa Traoré", "roles": ["ADMIN_RECRUITMENT"]}
```

La réponse est `{"user": {...}, "temporaryPassword": "k7mp-x2hd-9wqa-tr4e"}`. Aucun e-mail n'est envoyé : ce mot de passe
est à transmettre par un moyen privé. Il n'est affiché que cette fois et n'est plus accepté à la connexion après 7 jours
(`temporaryPasswordExpiresAt`). `POST /{id}/reset-password`, sans corps, en remet un nouveau au même format.

- PUT remplace l'e-mail, le nom et les rôles. L'état se change avec `/deactivate` et `/reactivate`. Un compte ne se supprime
  pas : l'historique des avis garde son nom.
- Désactivation, changement de rôles et nouveau mot de passe s'appliquent dès la requête suivante de la personne.
- 409 si l'on se désactive, change ses propres rôles ou réinitialise son propre mot de passe, et s'il ne restait plus de
  SUPER_ADMIN actif.
- Filtres : `q` (nom ou e-mail, sans casse ni accents), `role`, `active`. Tris : `fullName`, `email`, `lastLoginAt`,
  `createdAt`.

## Avis de recrutement

### Saisie

`POST /api/v1/admin/notices` crée un brouillon ; seul `title` est exigé. Laisser à `null` ce que la source ne
communique pas.

```json
{
  "title": "Recrutement d'infirmiers",
  "description": "Texte original de l'avis",
  "language": "FR",
  "organizationId": "...",
  "countryId": "...",
  "categoryId": "...",
  "sourceId": "...",
  "sourceUrl": "https://exemple.test/avis/12",
  "publicationDate": "2026-12-28",
  "type": "CONCOURS",
  "deadline": "2027-01-15",
  "positionCount": 20,
  "educationLevel": "BEPC",
  "locality": "Ouagadougou",
  "applicationUrl": null
}
```

- Exigés avant la vérification : `description`, `language` (`FR`, `EN`), `organizationId`, `countryId`, `categoryId`,
  `sourceId`, `sourceUrl`, `publicationDate`. Ceux qui manquent sont listés dans `missingFields`.
- Facultatifs : `type` (`CDI`, `CDD`, `STAGE`, `CONCOURS`, `CONSULTANCE`, `BOURSE`, `FORMATION`), `deadline`, `positionCount`,
  `educationLevel`, `locality`, `applicationUrl`.
- `description` est du texte brut : le client doit l'échapper à l'affichage.

### Statuts

`POST /api/v1/admin/notices/{id}/transitions` avec `{"action": "VALIDATE", "version": 3, "comment": null}`.

| `action` | Depuis | Vers |
|---|---|---|
| `SUBMIT` | BROUILLON | A_VERIFIER |
| `VALIDATE` | A_VERIFIER | VALIDE |
| `REJECT` (motif obligatoire) | A_VERIFIER | REJETE |
| `PUBLISH` | VALIDE | PUBLIE |
| `SUSPEND` (motif obligatoire) | PUBLIE | SUSPENDU |
| `RESUME` | SUSPENDU | PUBLIE |
| `RETURN_TO_DRAFT` | A_VERIFIER, VALIDE, SUSPENDU, EXPIRE, REJETE | BROUILLON |
| `ARCHIVE` | BROUILLON, PUBLIE, SUSPENDU, EXPIRE, REJETE | ARCHIVE (définitif) |

- `allowedActions` donne les actions possibles : l'interface n'a pas à recopier ce tableau.
- Un avis ne se modifie qu'aux statuts BROUILLON et A_VERIFIER. Pour corriger un avis publié : `SUSPEND`,
  `RETURN_TO_DRAFT`, modification, puis nouvelle vérification.
- `version` est obligatoire dans PUT et dans les transitions. Si l'avis a changé depuis sa lecture, la réponse est 409 :
  on ne peut donc pas valider un contenu que l'on n'a pas relu.
- Le jour de `deadline` est inclus, en UTC. Ensuite l'avis n'est plus public, et passe à EXPIRE dans l'heure.

### PDF d'origine

`POST /api/v1/admin/notices/{id}/documents`, en `multipart/form-data` : `file`, `kind` (`AVIS_ORIGINAL` ou `PIECE_JOINTE`) et
`version`, celle de l'avis relu. Réponse 201 :

```json
{"id": "...", "kind": "AVIS_ORIGINAL", "fileName": "avis.pdf", "size": 245760, "addedAt": "2026-12-29T10:15:00Z"}
```

- Un PDF de 10 Mo au plus, cinq par avis. Le même fichier ne se joint qu'une fois (409).
- Aux statuts BROUILLON et A_VERIFIER seulement, comme le reste de l'avis.
- `DELETE .../documents/{documentId}?version=4` retire un document. Ajout et retrait changent `version` : relire l'avis ensuite.
- Pour les visiteurs, la fiche de l'avis porte la même liste dans `documents`. Le PDF se lit à
  `/api/v1/public/notices/{id}/documents/{documentId}`.

### Collecte et doublons

Le dépôt de brouillons par un programme externe est décrit dans [COLLECTION.md](COLLECTION.md). Un avis déposé ainsi
porte `collectedAt`, et `collectedOrganization` si la source cite un organisme.

`GET /api/v1/admin/notices/{id}/duplicates` renvoie cinq avis au plus qui décrivent peut-être la même offre, quels que
soient leur statut et leur origine. C'est un signalement : rien n'est bloqué.

`GET /api/v1/admin/notices/duplicates` renvoie, page par page (10 par défaut), les paires d'avis à comparer :
`{"samePage": false, "likeness": 82, "first": {...}, "second": {...}}`. `samePage` signale une même page d'origine, et `likeness`
la ressemblance des titres en pourcentage. `POST .../duplicates/distinct` avec `{"firstId": "...", "secondId": "..."}` déclare que
les deux avis sont différents : la paire n'est plus proposée. Pour écarter un doublon, utiliser les transitions ordinaires.

`GET /api/v1/admin/notices` accepte aussi `complete` : `true` pour les avis dont les informations obligatoires sont renseignées,
`false` pour les autres.

`GET /api/v1/admin/collection` renvoie les chiffres de la collecte et des référentiels ; `/usage` donne le nombre d'avis par source
et par catégorie, et celui des organismes par secteur. Ce sont des totaux, sans donnée personnelle.

`POST /api/v1/admin/collection/notices` importe en brouillon une offre d'une liste relue par un administrateur : voir
[COLLECTION.md](COLLECTION.md#importer-une-liste-doffres).

### Recherche

Filtres combinables de `GET /api/v1/public/notices`, également acceptés par `/api/v1/admin/notices` :

| Paramètre | Rôle |
|---|---|
| `q` | Mots-clés, tous exigés : titre, description, localité, traduction publique, nom ou sigle de l'organisme |
| `country`, `category` | Codes, répétables : `country=BF&country=ML`. Sans pays : tous |
| `type` | Type d'avis, répétable : `CDI`, `CDD`, `STAGE`, `CONCOURS`, `CONSULTANCE`, `BOURSE`, `FORMATION` |
| `sector` | Secteur de l'organisme, répétable : `ADMINISTRATION`, `ENTREPRISE_PUBLIQUE`, `ENTREPRISE_PRIVEE`, `ONG`, `ORGANISATION_INTERNATIONALE` |
| `organizationId` | Identifiant, à chercher avec `/api/v1/public/organizations?q=` |
| `educationLevel` | Niveau (`CEP`, `BEPC`, `CAP_BEP`, `BAC`, `BAC2`, `LICENCE`, `MASTER`, `DOCTORAT`), reconnu sous ses écritures courantes, ou fragment de texte |
| `locality` | Fragment de texte |
| `publishedFrom`, `publishedTo` | Bornes incluses sur la date de publication de la source |
| `deadlineFrom`, `deadlineTo` | Bornes incluses sur la date limite |
| `status` | Administration seulement, répétable |
| `collected` | Administration seulement : `true` pour les avis collectés, `false` pour les avis saisis |

Les textes sont comparés sans tenir compte de la casse ni des accents. Tris publics : `publishedAt` (par défaut, du plus
récent au plus ancien), `publicationDate`, `deadline`, `title`, et `relevance` : les avis dont le
titre contient les mots-clés d'abord.

## Traductions

Un avis a au plus une traduction, dans l'autre langue (`FR` ou `EN`). Elle s'ajoute à l'original, qui n'est jamais modifié.
Aucun texte n'est traduit automatiquement.

`GET /api/v1/admin/notices/{id}/translation` répond toujours 200 pour un avis existant. `state` vaut :

| `state` | Sens | Visible du public |
|---|---|---|
| `ABSENTE` | Pas encore traduit | Non |
| `A_VERIFIER` | Enregistrée sans relecture | Non |
| `VERIFIEE` | Comparée avec l'original par un administrateur | Oui, si l'avis est public |
| `PERIMEE` | Le titre, le texte ou la langue de l'original a changé depuis | Non |

`PUT` sur la même adresse enregistre le texte :

```json
{
  "title": "Recruitment of nurses",
  "description": "Full translated text",
  "verified": true,
  "originalFingerprint": "...",
  "version": null
}
```

- `verified` : `true` si l'auteur a comparé ce texte avec l'original. Une modification envoyée avec `false` masque la
  traduction au public.
- `originalFingerprint` et `version` : renvoyer les valeurs lues. 409 si l'original ou la traduction a changé depuis.
- Possible à tout statut sauf ARCHIVE, sans suspendre l'avis ; 409 si le texte ou la langue de l'avis manque
  (`editable` vaut alors `false`).

Dans la consultation publique, `translation` est `null` ou contient `language`, `title` et, sur la fiche d'un avis,
`description`. Les champs `title`, `description` et `language` restent toujours ceux de l'original : un client qui
affiche la traduction doit le dire et laisser accès à l'original.

## Signalements

`POST /api/v1/public/notices/{id}/reports`, sans compte, avec `{"reason": "DATE_LIMITE", "message": null}`. Réponse 204.

- `reason` : `DATE_LIMITE`, `LIEN`, `CONTENU` (autre information fausse), `OFFRE_CLOSE`, `FRAUDE` ou `AUTRE`.
- `message` : texte brut, 1 000 caractères au plus, obligatoire pour `AUTRE`.
- 404 si l'avis n'est pas visible du public ; 409 s'il a déjà 20 signalements à traiter ; 429 après 20 signalements en une
  heure depuis la même adresse IP.

`GET /api/v1/admin/reports` accepte les filtres `status` et `reason`, répétables, `noticeId`, et `q` (titre de l'avis ou
message). `GET /api/v1/admin/reports/counts` donne le nombre de signalements par statut. Tris : `createdAt` (par
défaut, du plus récent au plus ancien) et `handledAt`.

`POST /api/v1/admin/reports/handling` avec `{"ids": ["..."], "outcome": "CORRIGE", "comment": null}` : `CORRIGE` ou
`SANS_SUITE`. Réponse 204. Le traitement est définitif et ne modifie pas l'avis. Si l'un des signalements est déjà traité,
la réponse est 409 et aucun n'est changé.

## Candidats

`GET /api/v1/admin/candidates` accepte `q` (nom, e-mail, téléphone), `state` (`ACTIF`, `NON_VERIFIE`, `SUSPENDU`), `country`
(`BF`, `ML`, `NE`) et `page`. Le pays est déduit de l'indicatif du téléphone : il est absent sans téléphone.
`/counts` donne `total`, `active`, `unverified` et `suspended`.

`POST /api/v1/admin/candidates/{id}/suspend` avec `{"reason": "..."}`, obligatoire, 500 caractères au plus : l'accès est coupé
aussitôt, rien n'est effacé et un abonnement continue de courir. Le motif reste dans le journal des actions même si le compte est
supprimé : il ne doit contenir ni nom ni coordonnées. `/reactivate` rend l'accès.

## Paramètres généraux

`GET` et `PUT /api/v1/admin/settings`. PUT demande la `version` relue (409 si elle a changé) et tous les réglages :

| Champ | Effet de `false` |
|---|---|
| `advertisingEnabled` | Aucune campagne n'est diffusée, même en cours, et `networkAds` vaut `false` |
| `alertEmailsEnabled` | Les alertes de nouveaux avis ne partent plus ; les codes de sécurité partent toujours |
| `orangeMoneyEnabled`, `moovMoneyEnabled`, `corisMoneyEnabled`, `waveEnabled` | Le moyen de paiement n'est plus proposé, dépôt direct compris ; sans aucun, l'achat est fermé |

La réponse ajoute `mailConfigured` et `paymentProvider`, en lecture seule. Les pays couverts se règlent avec
`PUT /api/v1/admin/countries/{id}`.

## Journal des actions

`GET /api/v1/admin/audit-log` réunit les actions sur les avis, les signalements traités, les référentiels, les formules Premium, les campagnes publicitaires, les paramètres et les comptes,
ainsi que les connexions des administrateurs, de la plus récente à la plus ancienne.

| Paramètre | Rôle |
|---|---|
| `type` | `NOTICE`, `REPORT`, `ORGANIZATION`, `SOURCE`, `CATEGORY`, `COUNTRY`, `ACCOUNT`, `PLAN`, `ADVERTISER`, `CAMPAIGN`, `CANDIDATE`, `SETTINGS`, `PAYMENT` (dépôts validés ou refusés), `DEPOSIT_ACCOUNT` ; plusieurs valeurs possibles |
| `q` | Texte cherché dans l'élément concerné, le détail ou le nom de l'auteur |
| `actorId` | Auteur de l'action |
| `from`, `to` | Premier et dernier jours inclus, en UTC (`AAAA-MM-JJ`) |

- `detail` est du texte brut : anciennes et nouvelles valeurs, motif ou note.
- `fromStatus` et `toStatus` ne concernent que les avis. `actorId` et `actorName` sont absents d'une action automatique.
- Pour un signalement, `subjectId` désigne l'avis, et `action` vaut `CORRIGE` ou `SANS_SUITE`.

## Tableau de bord

`GET /api/v1/admin/dashboard` renvoie des totaux, sans donnée personnelle :

- `publishedNotices`, `candidates`, `organizations`, `premiumSubscribers` : `total` actuel et valeur `thirtyDaysAgo`.
- `publishedByMonth` : avis en ligne à la fin de chacun des cinq derniers mois, puis maintenant, d'après l'historique des avis.
- `publishedByCountry` : avis en ligne par pays, zéro compris.

Un compte candidat supprimé et un organisme désactivé disparaissent aussi des valeurs passées.
`GET /api/v1/admin/notices/counts` renvoie le nombre d'avis pour chaque statut.

## Limite de requêtes

Les routes `/api/v1/public/**` acceptent 600 requêtes par minute et par adresse IP, dont 120 téléchargements de PDF. Au-delà, la
réponse est 429 `TOO_MANY_REQUESTS`, et `Retry-After` indique les secondes à attendre, 60 au plus. Voir aussi
[BACKEND.md](../architecture/BACKEND.md#consultation-publique).

## Pagination, tri et filtres

| Paramètre | Rôle |
|---|---|
| `page` | Numéro de page, à partir de 0 |
| `size` | Taille, 20 par défaut, 100 au maximum |
| `sort` | Champ et sens, par exemple `sort=nameFr,desc` |
| `q` | Fragment du nom ou du sigle (organismes), du nom (sources), sans tenir compte de la casse ni des accents |
| `countryId`, `active` | Filtres des organismes et des sources |
| `organizationId` | Filtre des sources |

```json
{"content": [], "page": 0, "size": 20, "totalElements": 0, "totalPages": 0}
```

## Erreurs

Format `application/problem+json` (RFC 9457) :

```json
{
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
| 401 | `INVALID_CREDENTIALS` | E-mail ou mot de passe incorrect, compte désactivé, ou mot de passe provisoire expiré |
| 401 | `INVALID_REFRESH_TOKEN` | Renouvellement refusé : se reconnecter |
| 401 | `UNAUTHENTICATED` | Jeton d'accès ou clé du collecteur absent, invalide, expiré ou retiré |
| 403 | `ACCESS_DENIED` | Rôle insuffisant |
| 404 | `NOT_FOUND` | Ressource ou route introuvable |
| 405, 406, 415 | `METHOD_NOT_ALLOWED`, `NOT_ACCEPTABLE`, `UNSUPPORTED_MEDIA_TYPE` | Requête incompatible |
| 413 | `PAYLOAD_TOO_LARGE` | Fichier de plus de 10 Mo |
| 409 | `CONFLICT` | Doublon, contrainte d'intégrité, version périmée, action impossible au statut actuel, avis déjà très signalé, 200 favoris ou limite de recherches enregistrées atteints, prix d'une formule changé |
| 429 | `TOO_MANY_REQUESTS` | Trop de requêtes publiques, d'échecs de connexion, d'inscriptions, de signalements ou d'achats commencés, ou limite quotidienne de la collecte atteinte ; voir `Retry-After` |
| 500 | `INTERNAL_ERROR` | Erreur interne, détaillée uniquement dans les journaux |
| 503 | `SERVICE_UNAVAILABLE` | Stockage des PDF, service de paiement ou aide à la rédaction injoignable ou non configuré |
