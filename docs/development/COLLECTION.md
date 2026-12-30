# Collecte assistée

Un programme externe (le « collecteur », par exemple une tâche planifiée) cherche des offres et les dépose dans JobKibar
en **brouillon**. Un administrateur les relit, les valide et les publie. JobKibar ne parcourt lui-même aucun site.

## Règles appliquées par l'API

- **Accès limité.** Le collecteur utilise une clé, `JOBKIBAR_COLLECTOR_KEY`, qui n'ouvre que `/api/v1/collection/**`.
  Il peut lister les sources autorisées et déposer un brouillon, rien d'autre : ni lire, ni modifier, ni valider, ni
  publier un avis. Ce n'est pas un compte : il n'a pas de rôle et ne peut pas se connecter à l'administration.
- **Sources autorisées.** Une offre n'est acceptée que si sa source est active et marquée « collecte assistée
  autorisée » dans l'administration, et si son adresse est sur le domaine de cette source ou l'un de ses sous-domaines.
  Seul le domaine est comparé : prudence avec un site qui héberge plusieurs éditeurs.
- **Rien d'inventé.** Un organisme n'est rattaché que si son nom ou son sigle correspond exactement à une seule fiche
  active, compatible avec le pays. Sinon l'administrateur voit le nom cité par la source et choisit.
- **Pas de second dépôt.** Une page déjà connue ne crée pas de nouveau brouillon, même si l'avis a été rejeté, archivé
  ou saisi à la main. `www.`, `http` ou `https`, les paramètres de suivi (`utm_...`) et l'ancre simple sont ignorés.
- **Doublons possibles.** La même offre vue sur un autre site est acceptée, puis signalée à l'administrateur sur la page
  de l'avis : même lien d'origine, ou titre proche sans contradiction de pays ni d'organisme.
- **Quantité limitée.** 200 brouillons créés par période de 24 heures, modifiable avec `JOBKIBAR_COLLECTOR_DAILY_LIMIT`.
  Au-delà, une nouvelle offre est refusée ; une offre déjà connue est toujours reconnue et ne compte pas.

Avant d'autoriser une source, vérifier ses conditions d'utilisation. L'autorisation est un choix de l'administrateur :
aucune source n'est autorisée par défaut.

## Ouvrir l'accès

Mettre dans `.env` une valeur aléatoire (commande dans [LOCAL_SETUP.md](LOCAL_SETUP.md#2-configuration)), puis redémarrer
l'API :

```dotenv
JOBKIBAR_COLLECTOR_KEY=...
```

Laisser la variable vide ferme la collecte. Pour retirer l'accès à une clé divulguée, la changer et redémarrer.

## Essayer sous Windows (PowerShell)

Dans l'administration, page **Sources**, créer une source d'adresse `https://exemple.test` avec la collecte autorisée.
Adapter le port, puis coller la clé :

```powershell
$api = "http://localhost:8080/api/v1/collection"
$entetes = @{ Authorization = "Bearer COLLER_LA_CLE_ICI" }

$source = (Invoke-RestMethod "$api/sources" -Headers $entetes).content | Where-Object url -eq "https://exemple.test"

$offre = @{
  sourceId = $source.id
  sourceUrl = "https://exemple.test/offres/1"
  title = "Essai de collecte : infirmier"
  organizationName = "Clinique d'essai"
  countryCode = "BF"
} | ConvertTo-Json
$octets = [System.Text.Encoding]::UTF8.GetBytes($offre)
Invoke-RestMethod "$api/notices" -Method Post -Headers $entetes -ContentType "application/json" -Body $octets
```

La réponse contient `CREATED`, et l'avis apparaît dans **Avis** avec la mention « Collecte ». Relancer la dernière ligne
répond `ALREADY_KNOWN`, sans créer de second brouillon.

## Contrat de dépôt

`GET /api/v1/collection/sources` donne les sources à parcourir. Les codes des pays et des catégories sont publics :
`/api/v1/public/countries` et `/api/v1/public/categories`.

`POST /api/v1/collection/notices` :

| Champ | Règle |
|---|---|
| `sourceId`, `sourceUrl`, `title` | Obligatoires |
| `reference` | Seulement si une même page présente plusieurs offres : valeur stable propre à chacune, 100 caractères au plus. Sans elle, seule la première offre de la page est enregistrée |
| `organizationName` | Nom écrit par la source, 200 caractères au plus |
| `countryCode`, `categoryCode` | Codes actifs, ou `null` si la source ne permet pas de trancher |
| `description` | Texte original brut, dans sa langue (`language` : `FR` ou `EN`) |
| `publicationDate`, `type`, `deadline`, `positionCount`, `educationLevel`, `locality`, `applicationUrl` | Comme pour la [saisie](API.md#saisie) ; `null` si la source ne le dit pas |

| Réponse | Sens |
|---|---|
| 201, `{"outcome": "CREATED", "noticeId": "...", "title": "..."}` | Brouillon créé |
| 200, `{"outcome": "ALREADY_KNOWN", ...}` | Offre déjà connue, rien n'est enregistré |
| 400, `errors[].code` = `CollectionNotAuthorized` | Source inconnue, désactivée ou non autorisée |
| 400, `errors[].code` = `OutsideSource` | L'adresse n'est pas sur le site de la source |
| 400, `errors[].code` = `DeadlinePassed` | Offre déjà close |
| 401 | Clé absente, fausse, ou collecte fermée |
| 429 | Limite quotidienne atteinte : arrêter et reprendre plus tard |
| 409 | Dépôt simultané de la même offre : elle est enregistrée une seule fois |

## Importer une liste d'offres

Tant que l'API n'est pas en ligne, une tâche planifiée ne peut pas y déposer ses offres. Un administrateur colle alors sa
liste dans **Collecte & Référentiels > Importer une liste** (`/collecte/import`), contrôle ce qui en est compris, puis crée
un brouillon par offre retenue.

- La lecture se fait dans le navigateur. Une offre commence par un titre Markdown (`## 1. ...`) ou une ligne `Titre : ...`,
  suivi de lignes `Libellé : valeur`. La page propose une consigne à copier, qui donne le format le plus sûr.
- Une information douteuse reste vide : deux dates, deux types, plusieurs pays, domaine qui n'est pas une catégorie. Un domaine
  abrégé qui n'en désigne qu'une seule (« Santé » pour « Santé et action sociale ») est repris, avec la mention « à vérifier ». Le texte
  d'origine et les sources citées sont gardés dans l'historique de l'avis, 1 000 caractères au plus.
- Le lien vers l'avis d'origine est obligatoire : il sert à reconnaître une offre déjà enregistrée. Une offre close est refusée.
- L'administrateur choisit ce qu'il importe : la source n'a pas à être ouverte à la collecte assistée. Les conditions d'utilisation du site restent
  à respecter : ne pas recopier le texte d'un site d'annonces.
- L'organisme et la source sont rattachés s'ils sont reconnus (nom ou sigle exact ; une seule source active sur le même
  domaine). Sinon l'aperçu propose de les créer, avec le nom cité et l'adresse du site ; un organisme au nom proche est
  signalé et l'administrateur choisit. Une fiche ainsi créée n'a ni pays ni secteur, et sa source reste fermée à la collecte.
- Coller de nouveau une liste renseigne l'organisme et la source des brouillons où ils manquent, sans rien remplacer.
- La limite quotidienne ne bloque pas un import, mais les brouillons importés comptent dans celle du collecteur.

`POST /api/v1/admin/collection/notices` reçoit une offre à la fois, avec un compte `SUPER_ADMIN` ou `ADMIN_RECRUITMENT`. Les
champs et les réponses sont ceux du dépôt, sauf : pas de `sourceId` ni de `reference`, et en plus `organizationId`,
`createOrganization`, `createSource` et `comment` (1 000 caractères au plus, pour ce qui n'a pas de champ). La réponse
`COMPLETED` signale un brouillon connu qui vient de recevoir son organisme ou sa source.
`GET /api/v1/admin/collection/references?organizationName=...&countryCode=...&sourceUrl=...` donne le rapprochement affiché
dans l'aperçu, sans rien enregistrer.

## Pas encore en place

- La recherche des offres elle-même. Elle demande une API hébergée et accessible du collecteur, en HTTPS.
- Le document original (PDF) : il attend le choix du fournisseur S3.
