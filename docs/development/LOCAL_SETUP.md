# Installation locale sous Windows

Toutes les commandes sont en PowerShell. Sauf mention contraire, elles partent de la racine du dépôt,
par exemple `D:\Application\JobKibar`.

## 1. Prérequis

| Logiciel | Version | Vérification |
|---|---|---|
| JDK | 21 | `java -version` |
| Docker Desktop (conteneurs Linux) | Récente | `docker version` |
| Git | Récente | `git --version` |
| Node.js (administration web) | 24 LTS, 24.15 au minimum | `node --version` |

Maven n'est pas à installer : `mvnw.cmd` télécharge la bonne version au premier lancement.
`JAVA_HOME` doit désigner le JDK 21 :

```powershell
$env:JAVA_HOME          # doit afficher le dossier du JDK 21
```

## 2. Configuration

```powershell
Copy-Item .env.example .env
```

Remplacer dans `.env` chaque valeur `A_REMPLACER`. Ces lignes produisent une valeur aléatoire de
64 caractères ; les relancer pour chaque secret :

```powershell
$octets = New-Object byte[] 32
[System.Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($octets)
-join ($octets | ForEach-Object { $_.ToString("x2") })
```

| Variable | Rôle |
|---|---|
| `POSTGRES_SUPERUSER`, `POSTGRES_SUPERUSER_PASSWORD` | Administration du serveur PostgreSQL local |
| `JOBKIBAR_DB_HOST`, `JOBKIBAR_DB_PORT`, `JOBKIBAR_DB_NAME` | Emplacement de la base |
| `JOBKIBAR_DB_USER`, `JOBKIBAR_DB_PASSWORD` | Utilisateur applicatif |
| `JOBKIBAR_SERVER_PORT` | Port de l'API, 8080 par défaut |
| `JOBKIBAR_STORAGE_ENDPOINT`, `_REGION`, `_BUCKET`, `_ACCESS_KEY`, `_SECRET_KEY` | Stockage des PDF ; toutes vides : pas de PDF |
| `JOBKIBAR_STORAGE_PORT` | Port local du stockage, 19000 par défaut ; le même que dans `_ENDPOINT` |
| `JOBKIBAR_MAIL_HOST`, `_PORT`, `_USERNAME`, `_PASSWORD`, `_FROM` | Envoi d'e-mails ; `_HOST` vide : aucun e-mail |
| `JOBKIBAR_PUBLIC_URL` | Adresse du lien d'arrêt des alertes ; inutile en local, où elle vaut `http://localhost:PORT` |
| `JOBKIBAR_ALERTS_DAILY_LIMIT` | E-mails d'alerte par jour ; 200 par défaut, sans effet en local |
| `JOBKIBAR_PAYMENT_PROVIDER` | Prestataire de paiement ; inutile en local, où le simulateur est actif |
| `JOBKIBAR_AI_PROVIDER` | Aide à la rédaction ; inutile en local, où un simulateur est actif. `claude` appelle le vrai service |
| `JOBKIBAR_AI_CLAUDE_KEY` | Clé d'API d'Anthropic, obligatoire avec `claude` |
| `JOBKIBAR_AI_MONTHLY_BUDGET` | Dépense totale par mois, en dollars ; 20 par défaut |
| `JOBKIBAR_JWT_SECRET` | Clé de signature, 32 caractères au moins |
| `JOBKIBAR_JWT_ACCESS_TTL`, `JOBKIBAR_JWT_REFRESH_TTL` | Durées de vie des jetons (`PT15M`, `P7D`) |
| `JOBKIBAR_JWT_CANDIDATE_REFRESH_TTL` | Durée de la session d'un candidat, prolongée à chaque usage (`P90D`) |
| `JOBKIBAR_BOOTSTRAP_ADMIN_EMAIL`, `_PASSWORD`, `_NAME` | Premier administrateur (étape 5) |
| `JOBKIBAR_COLLECTOR_KEY` | Clé du programme de collecte, 32 caractères au moins ; vide : collecte fermée (voir [COLLECTION.md](COLLECTION.md)) |
| `JOBKIBAR_COLLECTOR_DAILY_LIMIT` | Brouillons acceptés de la collecte par 24 heures ; 200 par défaut |
| `JOBKIBAR_PUBLIC_REQUESTS_PER_MINUTE`, `JOBKIBAR_PUBLIC_DOWNLOADS_PER_MINUTE` | Limites de la consultation publique par adresse IP ; 600 et 120 par défaut |
| `JOBKIBAR_OPENAPI_ENABLED` | Active Swagger hors développement ; `false` par défaut |

`.env` est ignoré par Git et ne doit jamais être versionné. Une variable d'environnement Windows du même nom
est prioritaire sur ce fichier.

**`.env` créé avant l'ajout des PDF :** y ajouter les lignes `JOBKIBAR_STORAGE_...` de `.env.example`, avec une valeur aléatoire
pour `JOBKIBAR_STORAGE_SECRET_KEY`, puis relancer l'étape 3. Sans elles, Docker Compose s'arrête en nommant la variable
absente ; l'API, elle, démarre sans les PDF.

**`.env` créé avant l'ajout des e-mails :** y ajouter les lignes `JOBKIBAR_MAIL_...` de `.env.example`, puis relancer l'étape 3
et l'API. Sans elles, tout fonctionne sauf la vérification d'adresse, le mot de passe oublié et les alertes.

## 3. Démarrer PostgreSQL, le stockage des PDF et la boîte de réception

```powershell
docker compose --env-file .env -f infrastructure/docker-compose.yml up -d --wait
docker compose --env-file .env -f infrastructure/docker-compose.yml ps
```

Les trois conteneurs doivent être `healthy`. Au premier démarrage, ils créent la base, l'utilisateur applicatif et le bucket des
PDF. Ils n'écoutent que sur `127.0.0.1`. Le stockage local est un petit serveur S3 (VersityGW), sans compte ni achat.

Les e-mails de l'API se lisent sur <http://localhost:18025> : aucun ne part sur Internet, quelle que soit l'adresse. Ils
disparaissent quand le conteneur est supprimé.

Sur ce poste, les alertes n'attendent pas le lendemain matin : l'e-mail arrive dans la minute qui suit la publication d'un avis
répondant à une recherche enregistrée, si l'adresse du candidat est vérifiée.

Arrêter sans perdre les données :

```powershell
docker compose --env-file .env -f infrastructure/docker-compose.yml down
```

## 4. Démarrer l'API

```powershell
Set-Location backend
.\mvnw.cmd spring-boot:run
```

Cette commande active le profil `dev`, qui lit `..\.env` et ouvre Swagger. Les migrations Flyway s'exécutent
automatiquement au démarrage : il n'y a aucune commande à lancer.

Vérifier, dans une autre fenêtre :

```powershell
Invoke-RestMethod http://localhost:8080/api/v1/health
(Invoke-RestMethod http://localhost:8080/api/v1/public/countries).content
```

Consulter les migrations appliquées :

```powershell
docker exec -it jobkibar-postgres psql -U postgres -d jobkibar -c "select version, description, success from flyway_schema_history"
```

## 5. Créer le premier administrateur

1. Renseigner dans `.env` `JOBKIBAR_BOOTSTRAP_ADMIN_EMAIL` et `JOBKIBAR_BOOTSTRAP_ADMIN_PASSWORD`
   (12 à 72 caractères). Le nom est facultatif ; l'écrire sans accent dans ce fichier.
2. Démarrer l'API. Le journal indique « Premier SUPER_ADMIN créé ».
3. Vider `JOBKIBAR_BOOTSTRAP_ADMIN_PASSWORD` dans `.env`.

Ces variables sont ignorées dès qu'un SUPER_ADMIN existe : elles ne réinitialisent pas un mot de passe.
Les comptes suivants se créent dans l'administration web, page **Comptes**, et chacun change son mot de passe dans **Mon compte**.

Se connecter puis appeler une route protégée :

```powershell
$identifiants = @{ email = Read-Host "E-mail"; password = Read-Host "Mot de passe" } | ConvertTo-Json
$session = Invoke-RestMethod -Method Post -Uri http://localhost:8080/api/v1/auth/login -ContentType "application/json" -Body $identifiants
Invoke-RestMethod -Uri http://localhost:8080/api/v1/admin/countries -Headers @{ Authorization = "Bearer $($session.accessToken)" }
```

## 6. Swagger

Ouvrir <http://localhost:8080/swagger-ui.html>, exécuter `POST /api/v1/auth/login`, copier `accessToken`, puis le
coller dans **Authorize**. La description brute est sur <http://localhost:8080/v3/api-docs>.

## 7. Administration web

L'API doit être démarrée (étape 4) et le premier administrateur créé (étape 5). Dans une autre fenêtre, depuis la
racine du dépôt :

```powershell
Set-Location admin-web
npm.cmd ci          # la première fois, et après chaque mise à jour des dépendances
npm.cmd start
```

Ouvrir <http://localhost:4200> et se connecter avec le compte administrateur. Si l'API n'utilise pas le port 8080,
l'indiquer avant `npm.cmd start` : `$env:JOBKIBAR_SERVER_PORT = "8081"`.

### Essayer Premium

1. Dans l'administration, page **Premium**, créer une formule en vente.
2. Ouvrir <http://localhost:8080/premium/> et se connecter avec un compte candidat, créé dans l'application.
3. Choisir la formule, puis l'issue du paiement sur la page du simulateur. Aucun argent ne circule.

Pour essayer le dépôt direct, sans argent non plus :

1. Dans l'administration, en SUPER_ADMIN, ouvrir **Abonnements & Paiements**, puis **Numéros de dépôt**, et ajouter un numéro
   inventé, avec un code USSD comme `*144*2*1*75000000*{montant}#`.
2. Sur la page Premium, choisir cet opérateur sans la mention « (en ligne) », puis envoyer une référence inventée, par exemple
   `PP261230.1403.A12345`, et une image quelconque.
3. Dans **Paiements (en attente)**, valider ou rejeter la demande.

L'application affiche ensuite l'abonnement dans **Mon compte**. Sur ce poste, les abonnés reçoivent leurs alertes dans la minute,
comme les autres.

### Essayer une campagne publicitaire

1. Dans l'administration, page **Publicité**, créer une campagne qui commence aujourd'hui, avec un nouvel annonceur.
2. Sur la page de la campagne, ajouter une image si besoin (les lignes `JOBKIBAR_STORAGE_...` de `.env` sont alors nécessaires), puis
   **Mettre en diffusion**.
3. Dans l'application, tirer la liste vers le bas : la publicité apparaît après le 4e avis, ou après le dernier s'il y en a moins.

Les affichages et les clics se lisent sur la page de la campagne. Un compte Premium ne voit aucune publicité.

## 8. Tests

Docker Desktop doit être lancé : les tests d'intégration créent leurs propres PostgreSQL, stockage S3 et boîte de réception jetables, sans
toucher aux données de développement.

```powershell
Set-Location backend
.\mvnw.cmd clean verify
.\mvnw.cmd clean verify "-DskipITs"                      # sans Docker
.\mvnw.cmd verify "-Dit.test=AuthenticationIT"           # une seule classe d'intégration
```

Administration web, sans Docker ni API :

```powershell
Set-Location admin-web
npm.cmd test
npm.cmd run build
```

## 9. Dépannage

| Symptôme | Solution |
|---|---|
| `JOBKIBAR_JWT_SECRET doit contenir au moins 32 caractères` | Renseigner la clé dans `.env`, et lancer la commande depuis `backend` |
| `password authentication failed for user "jobkibar_app"` | Le mot de passe a changé après la création du volume : voir ci-dessous |
| Port 5432 déjà utilisé | Changer `JOBKIBAR_DB_PORT` dans `.env`, par exemple `5433`, puis relancer Compose et l'API |
| Port 19000 déjà utilisé | Changer le port dans `JOBKIBAR_STORAGE_PORT` **et** `JOBKIBAR_STORAGE_ENDPOINT` |
| « Le stockage des documents n'est pas configuré » | Remplir les lignes `JOBKIBAR_STORAGE_...` de `.env`, puis redémarrer l'API |
| « L'envoi d'e-mails n'est pas configuré » | Remplir les lignes `JOBKIBAR_MAIL_...` de `.env`, puis redémarrer l'API |
| Port 8080 déjà utilisé | Changer `JOBKIBAR_SERVER_PORT` dans `.env` |
| `JobKibar se compile avec Java 21` | Corriger `JAVA_HOME`, puis rouvrir PowerShell |
| `Could not find a valid Docker environment` pendant les tests | Démarrer Docker Desktop |
| `bad interpreter` ou `not found` dans les journaux de PostgreSQL | Le script `infrastructure/postgres/init/01-create-app-database.sh` est en CRLF : l'enregistrer en LF dans l'éditeur, puis repartir d'une base vierge |
| `npm.ps1 cannot be loaded because running scripts is disabled` | Taper `npm.cmd` au lieu de `npm` |
| « Le serveur est injoignable » dans l'administration | Démarrer l'API, et vérifier `JOBKIBAR_SERVER_PORT` dans la fenêtre de `npm.cmd start` |
| Port 4200 déjà utilisé | `npm.cmd start -- --port 4300` |
| 401 sur une route d'administration | Le jeton d'accès a expiré après 15 minutes : se reconnecter ou appeler `/auth/refresh` |

Lire les journaux de PostgreSQL :

```powershell
docker compose --env-file .env -f infrastructure/docker-compose.yml logs postgres
```

Repartir d'une base vierge. **Cette commande supprime définitivement toutes les données locales** :

```powershell
docker compose --env-file .env -f infrastructure/docker-compose.yml down --volumes
```
