# Architecture du backend

Ce document décrit le code en place. Les décisions validées restent dans [DECISIONS.md](DECISIONS.md).

## Versions

| Élément | Version | Fixée dans |
|---|---|---|
| Java | 21 | `backend/pom.xml` (contrôlée par Maven Enforcer) |
| Spring Boot | 4.2.1 | `backend/pom.xml` |
| springdoc-openapi | 3.3.1 | `backend/pom.xml` |
| Maven | 3.9.16 | `backend/.mvn/wrapper/maven-wrapper.properties` |
| PostgreSQL | 17.12 | `infrastructure/docker-compose.yml` et `PostgresTestConfiguration` |

Les autres versions (Spring Security, Hibernate, Flyway, Testcontainers...) sont fixées par le parent Spring Boot.

> Chaque branche de Spring Boot ne reçoit des correctifs gratuits que pendant une durée limitée : rester sur une version
> corrective récente et changer de branche avant la fin de son support.

## Modules

Package racine : `bf.jobkibar`.

| Module | État |
|---|---|
| `common` | Configuration, sécurité, erreurs, horodatage, pagination, santé |
| `common.audit` | Journal des actions sensibles |
| `identity` | Comptes administrateurs et candidats, rôles, connexion, renouvellement de jeton, mots de passe |
| `reference` | Pays, catégories, organismes, sources |
| `recruitment` | Avis : saisie, vérification, publication, expiration, historique, consultation publique, favoris des candidats |
| `collection` | Dépôt de brouillons par un collecteur externe, sur les sources autorisées, ou par import d'une liste (voir [COLLECTION.md](../development/COLLECTION.md)) |
| `moderation` | Signalements anonymes d'informations incorrectes et leur traitement |
| `common.mail` | Envoi d'e-mails par un serveur SMTP |
| `document`, `common.storage` | PDF joints aux avis : contrôle, métadonnées, stockage S3 |
| `translation` | Traduction d'un avis dans l'autre langue, relue par un administrateur |
| `notification` | Recherches enregistrées et alertes par e-mail |
| `candidacy` | Suivi par un abonné Premium de ses propres candidatures |
| `assistance` | Lettres de motivation et propositions pour le CV, entretiens simulés par intelligence artificielle, sans conserver les textes |
| `interview` | Fiches de préparation aux entretiens, écrites d'avance |
| `subscription` | Formules Premium et périodes achetées ; seul juge de l'accès Premium |
| `payment` | Paiements, prestataires Mobile Money, simulateur et dépôts directs |
| `advertising` | Annonceurs, campagnes publicitaires vendues directement, sélection à afficher et comptage |
| `reporting` | Suivi commercial : chiffres d'une période, listes des paiements et des abonnements, en lecture seule |
| `settings` | Réglages généraux de la plateforme, lus par la publicité, les alertes et le paiement |

### Couches d'un module

| Couche | Contenu | Règle |
|---|---|---|
| `api` | Contrôleurs REST, droits d'accès, documentation OpenAPI | N'expose jamais une entité JPA |
| `application` | Services transactionnels, DTO d'entrée et de sortie | Porte les règles métier |
| `domain` | Entités JPA | Ne dépend d'aucune autre couche |
| `infrastructure` | Repositories et requêtes | Utilisée par `application` uniquement |

Un module n'accède jamais au repository d'un autre module : il passe par son service (`ReferenceLookup`,
`UserDirectory`). Les avis référencent directement les entités de `reference`.

## Base de données

Flyway est seul responsable du schéma ; Hibernate le vérifie au démarrage (`ddl-auto: validate`).

| Migration | Contenu |
|---|---|
| `V1__create_reference_tables` | `country`, `category`, `organization`, `source`, extension `pg_trgm` |
| `V2__create_identity_tables` | `app_role`, `app_user`, `app_user_role`, `refresh_token` |
| `V3__seed_countries_and_roles` | BF, ML, NE et les trois rôles |
| `V4__create_recruitment_notice` | `recruitment_notice`, `recruitment_notice_event`, extension `unaccent` |
| `V5__seed_categories` | Les 16 catégories validées, en français et en anglais |
| `V6__add_notice_collection` | Provenance des avis collectés, fonction `url_key`, unicité d'une offre collectée |
| `V7__add_account_administration` | Mot de passe provisoire, version des jetons, `app_user_event` |
| `V8__create_notice_report` | `notice_report` |
| `V9__create_notice_translation` | `notice_translation`, empreinte de l'original et recherche dans la traduction publique |
| `V10__create_notice_document` | `notice_document` |
| `V11__add_candidate_accounts` | Sorte de compte, reprise d'un renouvellement, `favorite_notice` |
| `V12__add_email_codes` | Date de vérification de l'adresse, `email_code` |
| `V13__add_saved_searches` | `saved_search`, `alert_recipient`, `alerted_notice` |
| `V14__create_audit_log` | `audit_event`, vue `audit_log` |
| `V15__add_premium` | `premium_plan`, `payment`, `premium_subscription` |
| `V16__create_advertising` | `advertiser`, `campaign`, `campaign_country`, `campaign_daily_stat` |
| `V17__add_mobile_design_data` | Type `BOURSE`, `organization.sector`, `saved_search.sectors`, `alert_recipient.news_seen_at` |
| `V18__add_notifications_and_plans` | `favorite_organization`, réglages des notifications, `payment.method`, quatre formules si aucune n'existe |
| `V19__create_candidacy` | `candidacy` |
| `V20__add_candidate_profile` | `app_user.phone`, version et date d'acceptation des conditions |
| `V21__add_training_type` | Type `FORMATION` |
| `V22__add_notification_preferences` | `alert_recipient.muted_types`, `alert_recipient.alert_frequency` |
| `V23__lowercase_plan_names` | « 3 mois » au lieu de « 3 Mois », si le nom de départ n'a pas été changé |
| `V24__review_duplicates` | Paires d'avis déclarées différentes, et index de ressemblance des titres |
| `V25__describe_advertisers` | `advertiser.kind`, `advertiser.country_id`, index des paiements et des chiffres par jour |
| `V26__create_platform_settings` | `platform_settings` (une seule ligne), index des comptes par date d'inscription |
| `V27__add_deposits` | `deposit_account`, `deposit`, `deposit_sender`, `platform_settings.wave_enabled` |
| `V28__add_deposit_ussd_code` | `deposit_account.ussd_code`, `deposit.ussd_code` |
| `V29__complete_candidacy` | `candidacy.interview_time`, `candidacy.interview_place`, `candidacy.replies` |
| `V30__create_assistance` | `assistance_consent`, `assistance_usage`, `assistance_spending` |

- Identifiants UUID, dates en `TIMESTAMPTZ`, manipulées en UTC.
- `organization.country_id` et `source.country_id` sont facultatifs, pour les organismes régionaux.
- `source.collection_authorized` vaut `false` par défaut : un dépôt de la collecte assistée est refusé sur toute autre source.
- Les colonnes `collected_*` d'un avis gardent ce que le collecteur a déposé, même après correction : l'offre reste
  reconnue si elle est déposée de nouveau.
- Les référentiels ne se suppriment pas : on les désactive (`active = false`), car des avis y feront référence.
- Les contraintes de `recruitment_notice` interdisent, quel que soit le code appelant, de mettre en ligne un avis
  incomplet ou sans administrateur validateur.
- `recruitment_notice.search_text` est calculée par PostgreSQL. La recherche parcourt les avis publiés sans index
  textuel, ce qui convient à quelques milliers d'avis ; au-delà, prévoir un index trigramme.
- L'utilisateur applicatif possède sa base, mais n'a aucun privilège d'administration du serveur.

Ne jamais modifier une migration déjà appliquée sur un environnement partagé : en ajouter une nouvelle.

## Sécurité

Trois chaînes de filtres, sans session ni cookie :

1. **Routes publiques** : `/api/v1/health`, `/api/v1/auth/**`, `/api/v1/public/**`, la page `/premium/`,
   `/actuator/health`, Swagger.
   L'en-tête `Authorization` y est ignoré, pour qu'un jeton périmé ne bloque pas la consultation.
2. **Collecte** : `/api/v1/collection/**` n'accepte que la clé `JOBKIBAR_COLLECTOR_KEY`. Cette clé n'ouvre aucune autre
   route et les jetons des administrateurs n'ouvrent pas celle-ci. Elle ne correspond ni à un compte ni à un rôle.
3. **Tout le reste** exige un jeton valide ; `/api/v1/admin/**` exige en plus un rôle administratif, puis chaque
   contrôleur précise le sien avec `@PreAuthorize`.

Une nouvelle route est donc protégée par défaut. Seuls les avis au statut PUBLIE et encore ouverts sont servis sous `/api/v1/public/`.

### Droits

| Ressource | SUPER_ADMIN | ADMIN_RECRUITMENT | ADMIN_COMMERCIAL |
|---|---|---|---|
| Pays | Lecture et écriture | Lecture | Aucun |
| Catégories, organismes, sources, avis, signalements | Lecture et écriture | Lecture et écriture | Aucun |
| Comptes administrateurs | Lecture et écriture | Aucun | Aucun |
| Formules Premium | Lecture et écriture | Aucun | Lecture et écriture |
| Dépôts directs | Lecture et décision | Aucun | Lecture et décision |
| Numéros de dépôt | Lecture et écriture | Aucun | Lecture |
| Annonceurs et campagnes publicitaires | Lecture et écriture | Aucun | Lecture et écriture |
| Journal des actions | Lecture | Aucun | Aucun |

Un candidat n'accède qu'à `/api/v1/candidate/**` et à son mot de passe ; un administrateur n'accède pas à cet espace.

Personne ne peut se désactiver ni changer ses propres rôles, et il reste toujours un SUPER_ADMIN actif.

`docs/specifications/MVP.md` nomme le rôle `ADMIN_RECRUTEMENT` ; le code et la base utilisent `ADMIN_RECRUITMENT`.

### Jetons

- **Accès** : JWT signé en HS256, 15 minutes par défaut. Il contient l'identifiant du compte et ses rôles.
  Il contient aussi `ver`, comparée à `app_user.token_version` à chaque requête protégée (`AccessTokenGuard`). Désactiver un
  compte, changer ses rôles ou son mot de passe retire donc aussitôt ses jetons, au prix d'une lecture en base.
  Une simple déconnexion ne retire pas le jeton d'accès en cours.
- **Renouvellement** : valeur aléatoire de 256 bits, 7 jours par défaut, à usage unique. Seule son empreinte SHA-256
  est enregistrée. Réutiliser un jeton déjà échangé, ou se déconnecter, révoque toute la session issue de la même
  connexion.
- Changer `JOBKIBAR_JWT_SECRET` invalide immédiatement tous les jetons d'accès.

### Comptes candidats

Administrateurs et candidats partagent `app_user`, séparés par `account_type`, et le code des sessions. L'e-mail est unique
**par sorte de compte** : l'inscription publique ne peut ni révéler, ni occuper l'adresse d'un administrateur. Le rôle
`CANDIDATE` vient de la sorte de compte, pas de `app_role` : il ne s'attribue pas et ne se cumule pas.

- Seuls l'e-mail et l'empreinte du mot de passe sont enregistrés. Aucun historique n'est tenu.
- La suppression par le candidat efface réellement les lignes. Les sauvegardes les gardent 12 mois au plus, ce que
  l'application annonce : corriger ce texte si leur durée change.
- La session dure 90 jours, prolongés à chaque usage. Un renouvellement dont la réponse s'est perdue sur le réseau peut être
  repris (`refresh_token.successor_id`) ; la réutilisation d'un jeton dont le successeur a servi révoque toujours la session.
- L'adresse n'est vérifiée que si `email_verified_at` est rempli : ne rien lui envoyer d'autre que des codes avant cela.
- Un favori reste listé quand l'avis n'est plus public. Le contenu d'un avis suspendu, archivé ou en correction n'est pas montré.

### Codes envoyés par e-mail

Un candidat vérifie son adresse, ou remplace un mot de passe oublié, avec un code à six chiffres plutôt qu'un lien : il
fonctionne sans page web ni configuration propre à Android. Le remplacement ferme toutes les sessions : la personne qui
lit l'adresse reprend un compte ouvert à son nom par quelqu'un d'autre.

- `email_code` garde l'empreinte BCrypt du dernier code de chaque usage. Six chiffres se devinent vite : ce sont la durée
  (15 minutes), les 5 essais et les 5 envois par jour qui protègent. Ne pas assouplir l'un sans revoir les autres.
- Le code est enregistré avant l'envoi, qui se fait hors transaction. Si l'envoi échoue, il est effacé.
- `common.mail.Mailer` parle à tout serveur SMTP ; Brevo n'est qu'une configuration. Hors du poste local, il exige une
  connexion chiffrée. Les e-mails sont en texte seul, sans image de suivi ; ceux qui portent un code n'ont aucun lien.
- Un tiers qui connaît l'adresse peut faire envoyer 5 codes par jour, et remplacer ainsi un code en attente. Il n'obtient
  rien de plus : les codes n'arrivent qu'au titulaire.

### Alertes

`AlertJob` passe chaque heure de 7 h 05 à 20 h 05 UTC. Chaque candidat est traité au premier passage, puis plus avant 20 heures :
les autres passages rattrapent un arrêt du serveur ou une panne du fournisseur.

- `alerted_notice` garde les avis annoncés à chacun. Un avis remis en ligne n'est donc pas annoncé deux fois. Après 30 jours,
  un avis n'est plus une nouveauté et cet historique s'efface.
- L'envoi se fait hors transaction et l'historique s'écrit ensuite : un arrêt entre les deux répète un e-mail plutôt que de
  perdre des avis.
- Une adresse qui échoue attend le lendemain ; trois échecs de suite interrompent le passage.
- La clé du lien d'arrêt ne permet que de couper les alertes. Ouvrir le lien ne suffit pas, car des messageries visitent les
  liens pour les analyser. Sans `JOBKIBAR_PUBLIC_URL`, ce lien serait impossible : aucune alerte ne part.
- Prévu pour une seule instance de l'API : deux enverraient les alertes en double.
- Un abonné Premium est servi toutes les 4 heures au plus (`jobkibar.alerts.premium-interval`), dans la même plage horaire et la
  même limite quotidienne d'envois ; les autres, une fois par jour.

### Mots de passe

BCrypt, coût 12. Compte inconnu, compte désactivé et mot de passe faux renvoient la même réponse.
Le premier `SUPER_ADMIN` vient de variables d'environnement, sans aucune valeur par défaut.

Un compte administrateur est créé ou réinitialisé avec un mot de passe provisoire tiré au hasard, affiché une
seule fois et valable 7 jours. Tant qu'il n'est pas remplacé, le jeton d'accès ne porte aucun rôle.

Chaque opération sur un compte ou ses sessions verrouille d'abord sa ligne dans `app_user` : une connexion en cours ne peut
ni annuler une désactivation, ni survivre à un changement de mot de passe.

### Tentatives de connexion

`LoginThrottle` ferme la connexion à une adresse IP pendant 15 minutes au plus, avec une réponse 429, après 5 échecs sur un
même compte ou 20 échecs tous comptes confondus (100 pour les candidats, comptés à part). Un compte n'est jamais bloqué pour tout le monde : connaître l'e-mail
d'un administrateur suffirait sinon à l'empêcher de travailler.

- Les compteurs sont en mémoire : avec plusieurs instances de l'API, il faudrait les partager.
- Plusieurs personnes derrière la même adresse IP partagent ce second quota.
- Un candidat se connecte par e-mail ou téléphone. Le téléphone n'est pas vérifié, donc pas unique : donner le numéro d'un
  autre ne doit ni ouvrir son compte, ni l'en priver. `AuthService.loginCandidate` calcule toujours 3 empreintes, pour ne pas
  révéler par sa durée qu'un numéro est connu.
- Les inscriptions sont limitées à 30 par heure et par adresse IP (`RegistrationThrottle`).
- Derrière un reverse proxy, `SERVER_FORWARD_HEADERS_STRATEGY=native` est indispensable pour lire la véritable adresse. Sans
  proxy, ne pas l'activer : un client pourrait alors choisir l'adresse annoncée.

### Consultation publique

`PublicRateLimit` compte les requêtes sur `/api/v1/public/**` par adresse IP et par minute : 600 en tout, dont 120 PDF. Ouvrir
l'application demande quelques requêtes ; la limite laisse donc plus de cent personnes le faire dans la même minute
derrière une même adresse, comme celle d'un opérateur mobile. Elle arrête un programme qui aspire le site ou
sature le serveur depuis une adresse, pas une attaque venant de milliers d'adresses.

- Réglage sans nouvelle version : `JOBKIBAR_PUBLIC_REQUESTS_PER_MINUTE` et `JOBKIBAR_PUBLIC_DOWNLOADS_PER_MINUTE`.
- Aucune adresse n'est enregistrée. Les réserves indiquées pour les tentatives de connexion valent aussi ici.

### Signalements

Un signalement ne retire ni ne modifie jamais un avis : un administrateur décide. Ni l'adresse IP ni aucun identifiant du
visiteur n'est enregistré ; l'adresse sert seulement au compteur en mémoire de `ReportThrottle` (20 signalements par heure,
seuil large car les opérateurs mobiles partagent une adresse entre beaucoup d'abonnés). Un avis accepte au plus 20
signalements à traiter. Les réserves indiquées pour les tentatives de connexion valent aussi ici.

## Journal des actions

La vue `audit_log` réunit les historiques que tiennent déjà les avis, les comptes et les signalements avec la table `audit_event`,
qui reçoit le reste : référentiels et connexions réussies des administrateurs. Rien n'est écrit deux fois, et les actions
antérieures au journal y figurent quand leur module les avait consignées.

- Pour une nouvelle action sensible, appeler `AuditTrail` dans la transaction de l'action : l'une n'est jamais enregistrée sans
  l'autre. Ajouter si besoin une valeur à `AuditSubject`, et son libellé dans `admin-web`.
- Le détail est lisible par les super administrateurs : ni mot de passe, ni clé, ni donnée de candidat.
- L'API ne modifie et n'efface aucune ligne. Une personne ayant accès à la base le peut : la trace indépendante est dans les
  sauvegardes.
- Les connexions refusées n'y sont pas : elles viennent de n'importe qui. Les blocages figurent dans les journaux du serveur.
- Aucune adresse IP n'est enregistrée, celle des administrateurs comprise (décision de NBS, 2026-12-29). L'activité des candidats
  n'est pas suivie.
- La suspension d'un candidat y figure avec l'identifiant du compte et le motif, sans son nom ni son adresse e-mail.

## Documents

`recruitment` décide qui lit et modifie les documents d'un avis ; `document` contrôle le fichier et garde ses métadonnées ;
`common.storage.ObjectStorage` parle à n'importe quel fournisseur compatible S3.

- Les fichiers passent toujours par l'API, jamais par une adresse directe du stockage : le bucket reste privé, aucune clé ne
  quitte le serveur et un avis suspendu ferme aussitôt l'accès à ses PDF.
- Seul un contenu commençant par un en-tête PDF est accepté, quels que soient le nom et le type annoncés. Le fichier n'est
  ni modifié ni analysé par un antivirus. Il est toujours servi en pièce jointe.
- Ajouter ou retirer un PDF crée une nouvelle version de l'avis : on ne valide pas un document que l'on n'a pas vu.
- Un document retiré n'est plus servi, mais sa ligne et son fichier sont conservés. L'API ne supprime rien dans le bucket ;
  un fichier à effacer pour de bon (données personnelles, par exemple) s'efface chez le fournisseur, sous sa clé `object_key`.
- Sans configuration de stockage, l'API démarre et répond 503 sur les seuls documents.
- La limite de 10 Mo est fixée à quatre endroits : `application.yml`, `DocumentService`, `admin-web` (`core/documents.ts`) et le
  `Caddyfile`.

## Traductions

Une traduction porte l'empreinte du titre, du texte et de la langue de l'original. Si l'un d'eux change, elle n'est plus
servie ni cherchée, sans qu'aucun code ait à l'invalider. L'empreinte est calculée à deux endroits, qui doivent rester
identiques : `RecruitmentNotice.originalFingerprint()` et la fonction PostgreSQL `notice_fingerprint`.

`recruitment` ne dépend pas de `translation` : il déclare l'interface `VerifiedTranslations`, que ce module fournit. Seule la
recherche appelle une fonction SQL qui lit `notice_translation`. Chaque enregistrement figure dans l'historique de l'avis.

## Suivi des candidatures

- Écrire exige un abonnement en cours (403, `PREMIUM_REQUIRED`). Lire et effacer restent possibles ensuite : ce sont les notes de la
  personne.
- Le titre et l'organisme sont copiés au début du suivi, car un avis retiré n'est plus public. Un avis non public ne peut pas entrer
  dans le suivi, mais une candidature déjà suivie se met toujours à jour.
- Chaque étape garde sa date. Revenir à une étape efface les dates des suivantes.
- La date limite et la catégorie viennent de l'avis à chaque lecture : une prolongation se voit sans rien recopier.
- Les réponses reçues sont notées par la personne et gardées en JSON dans la candidature : elles ne se cherchent jamais seules.
- Les documents envoyés ne quittent pas le téléphone. Le serveur ne les connaît pas.
- Ces données appartiennent au candidat : elles ne sont ni journalisées ni visibles dans l'administration, et s'effacent avec le compte.

## Aide à la rédaction

- `AssistanceService` vérifie dans l'ordre : prestataire et plafond de dépense, abonnement, accord, avis public pour une lettre, limite du mois
  (`jobkibar.assistance.letters-per-month`, 10, `cv-per-month`, 5, et `interviews-per-month`, 3, avec deux bilans chacun). Il ne garde aucune connexion à la base pendant l'appel, qui peut durer 150 secondes, et
  n'en lance pas plus de 20 à la fois.
- **Rien n'est conservé** : ni CV, ni lettre, ni proposition, ni réponse d'entretien, ni texte dans les journaux. La base garde l'accord (date, version, prestataire, retrait),
  un compteur par candidat et par fonction et la dépense totale du mois. L'application retire l'identité du CV avant l'envoi, et l'ajoute au PDF.
- Une demande est comptée avant l'appel et rendue si le prestataire est en panne. Un refus du prestataire reste compté : répété, il
  épuiserait le plafond commun.
- `JOBKIBAR_AI_MONTHLY_BUDGET` (20 dollars) ferme l'aide à tous jusqu'au mois suivant. Les appels déjà commencés se terminent : le
  dépassement possible est de quelques centimes. Fixer aussi une limite de dépense chez le prestataire.
- L'offre et le CV sont des textes extérieurs : ils sont placés entre balises, et la consigne interdit d'obéir à leur contenu, d'inventer
  et de taire ce qui manque. La personne relit toujours la lettre.
- Pour le CV, le prestataire reçoit des textes séparés et ne répond que par des remplacements : `AssistanceService` écarte ceux qui sont
  inconnus, répétés, identiques ou trop longs. Le serveur ne modifie jamais un CV, qu'il n'a pas.
- Un entretien simulé tient en deux appels, questions puis bilan, comptés à part. L'application renvoie les questions avec les réponses.
- `CONSENT_SINCE` est la première version du texte d'accord qui couvre toutes les fonctions. La changer redemande l'accord à tous.
- Tant qu'aucun prestataire n'est configuré, ni l'application ni la page d'achat n'annoncent cette aide (`/public/assistance`).

### Changer de prestataire d'intelligence artificielle

Écrire un composant Spring qui implémente `WritingProvider` et donner son `code()` à `JOBKIBAR_AI_PROVIDER`. Chaque candidat devra
donner un nouvel accord. `claude` (Claude Haiku, client officiel d'Anthropic) demande `JOBKIBAR_AI_CLAUDE_KEY`. `simulateur` n'existe
qu'avec les profils `dev` et `test` : en production, l'API refuse de démarrer si on le demande. Le tarif du modèle est dans
`ClaudeWriter` : le vérifier avant d'en changer.

## Fiches d'entretien

- Les textes sont dans `resources/interview/guides_fr.json` et `guides_en.json` : une fiche `GENERAL` et une par catégorie d'avis,
  avec les mêmes codes dans les deux langues. Corriger un texte demande une nouvelle version de l'API, pas de l'application.
- `GENERAL` est ouverte à tout compte candidat. Les autres fiches ne donnent que leur titre sans abonnement en cours : leur contenu
  n'est pas envoyé.

## Notifications dans l'application

`NotificationService` calcule la liste à chaque lecture : rien n'est enregistré par notification, donc rien à purger ni à
corriger quand un avis est retiré. Seule la date de dernière consultation est gardée, pour compter les nouvelles.

- Sources : recherches dont l'alerte est active, organismes suivis, avis favoris, abonnement et adresse à vérifier. Un avis qui
  répond à plusieurs d'entre elles n'est annoncé qu'une fois.
- À partir de trois offres le même jour pour une même recherche ou un même organisme, une seule notification les regroupe.
- Un favori proche de sa fin est rappelé trois jours avant, puis le dernier jour. Il ne l'est plus si sa candidature est partie.
- Pour un abonné Premium, une candidature à envoyer et un entretien sont rappelés au même rythme.
- `notification` interroge les services des autres modules (`PremiumAccess`, par exemple), jamais leurs tables.

## Premium et paiement

`subscription` vend, `payment` encaisse et ignore ce qui est vendu : il prévient par l'interface `PaymentConfirmation`.
`PremiumAccess` répond à la seule question utile aux autres modules : ce candidat est-il Premium maintenant ?

- Un abonnement est une période, sans tâche d'expiration ni renouvellement automatique : passé `ends_at`, l'accès cesse de
  lui-même. Un nouvel achat prolonge la période en cours.
- Durée et prix sont copiés à l'achat : modifier une formule ne change rien aux achats passés. Le client renvoie le prix qu'il a
  affiché, et l'API refuse s'il a changé.
- La migration V18 crée les formules des maquettes (1, 3, 6 et 12 mois : 500, 1 200, 2 000 et 3 500 FCFA) seulement si aucune
  formule n'existe. Elles se modifient ensuite dans l'administration. La page signale comme
  « Populaire » celle de 90 jours, choix de la maquette et non mesure des ventes.
- La page `/premium/` (`resources/static/premium`) est servie par l'API, sans dépendance ni script en ligne. L'application ne
  montre aucun prix, et un lien d'achat seulement hors de Google Play (voir [MOBILE.md](MOBILE.md)). L'abonnement et l'historique des paiements s'y consultent aussi.

### Ce qui confirme un paiement

Pour un paiement en ligne, uniquement la réponse du prestataire à `MobileMoneyProvider.check`, si la référence, le montant et la devise sont ceux que
l'API a enregistrés. Une notification, même authentique, ne fait que déclencher cette vérification.

| Statut | Sens |
|---|---|
| `EN_ATTENTE` | Aucune réponse définitive : Premium reste fermé |
| `CONFIRME` | Vérifié chez le prestataire. Définitif |
| `ECHOUE`, `EXPIRE` | Refusé, ou sans issue après 24 heures |

- La ligne du paiement est verrouillée pendant la confirmation : une notification répétée ou simultanée n'ouvre pas deux périodes.
- `PaymentJob` revérifie toutes les deux minutes les paiements en attente : une notification perdue ne prive personne de son achat.
- Une confirmation arrivée après un échec ou une expiration est acceptée, car la personne a payé.
- Le paiement survit à la suppression du compte, sans lien avec la personne. S'il est confirmé ensuite, le journal le signale
  « à rembourser ». Un montant différent y est signalé aussi et n'ouvre rien.

### Dépôt direct, en attendant un prestataire

La personne dépose l'argent sur un numéro de JobKibar, puis envoie son numéro, l'identifiant de la transaction et une capture. Un
administrateur les compare au relevé de l'opérateur, puis valide ou refuse. Le dépôt est un `payment` du prestataire `depot` :
l'abonnement, l'historique et les revenus ne le distinguent pas d'un paiement en ligne.

- Aucun numéro n'existe au départ : l'achat s'ouvre avec le premier. Seul un SUPER_ADMIN les modifie, car changer un numéro
  détourne l'argent. Une commande commencée garde le numéro et le code USSD qu'elle a montrés.
- Le code USSD de chaque opérateur se règle dans l'administration. `{montant}` y est remplacé par le prix ; un opérateur sans code
  montre son numéro.
- Une transaction déclarée ou validée ne peut plus servir, chez aucun opérateur : un index unique l'impose. La comparaison
  ignore la casse, la ponctuation et les confusions O/0 et I/L/1. Un refus la libère.
- La capture ne prouve rien à elle seule, car elle se falsifie. Elle est obligatoire, réduite en JPEG par la page ou l'application, gardée en base et
  effacée dès la décision. Le téléphone et la capture partent aussi avec le compte.
- Sans déclaration, la commande expire après 7 jours. Un dépôt déclaré n'expire jamais.
- Validation et refus sont inscrits au journal des actions.

### Ajouter un prestataire

1. Écrire un composant Spring qui implémente `MobileMoneyProvider`. Ses clés viennent de variables d'environnement. `methods()`
   donne les seuls moyens de paiement couverts par le contrat : la page n'en propose pas d'autres.
2. Donner son `code()` à `JOBKIBAR_PAYMENT_PROVIDER`. Vide, les achats sont fermés (503) et le reste fonctionne.
3. Garder l'ancien composant tant que ses paiements ne sont pas tous terminés : chacun reste suivi par celui qui l'a ouvert.

Le prestataire `simulateur` n'existe qu'avec les profils `dev` et `test` : en production, l'API refuse de démarrer si on le
demande.

## Publicité

`advertising` gère les campagnes que JobKibar vend lui-même. Le paiement de l'annonceur se règle hors de l'application : le
montant convenu n'est qu'une note.

- **Premium** : un abonné ne reçoit aucune publicité. Le serveur en décide sur `/api/v1/candidate/campaigns`.
- **État** : `BROUILLON`, `PROGRAMMEE`, `EN_COURS`, `SUSPENDUE` ou `TERMINEE`, déduit du statut enregistré et des dates. Aucune tâche
  planifiée : une campagne commence et finit d'elle-même. Les dates sont incluses, en UTC.
- **Sélection** : cinq campagnes en cours au plus, tirées dans un ordre aléatoire, pour un emplacement et les pays consultés. La
  position de la personne n'est jamais utilisée.
- **Comptage** : un total d'affichages et de clics par campagne et par jour, sans rien garder du visiteur. Les routes sont
  publiques : ces chiffres sont indicatifs, un programme peut les gonfler dans la limite de `PublicRateLimit`.
- **Image** : le format et les dimensions sont lus dans le fichier, pas dans son nom. Chaque image a son identifiant, ce qui permet
  de la garder longtemps en cache. Une image remplacée reste dans le stockage.
- Annonceurs et campagnes ne se suppriment pas. Une campagne en cours se modifie, et le journal garde les anciennes valeurs.
- Les adresses évitent les mots « ads » et « publicité », que les bloqueurs filtrent.

## Erreurs

`GlobalExceptionHandler` traduit toutes les erreurs, y compris celles des filtres de sécurité, au format
`application/problem+json`. Le détail technique reste dans les journaux. Voir [API.md](../development/API.md#erreurs).

## Pas encore en place

- Prestataire Mobile Money réel : seul le simulateur existe. D'ici là, dépôt direct vérifié à la main.
  Remboursements et abonnements offerts dans l'administration.
- Notifications push par Firebase, prévues par `DECISIONS.md` : les alertes ne partent que par e-mail.
- Le journal dit qui a modifié un avis et quand, mais pas quels champs ont changé.
- Configuration CORS : inutile tant que l'administration est servie sur la même origine que l'API (voir
  [ADMIN_WEB.md](ADMIN_WEB.md)).
