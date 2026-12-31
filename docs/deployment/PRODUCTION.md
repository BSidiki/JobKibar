# Mise en ligne

Pour des essais sur un PC personnel, sans VPS, suivre [HOME_SERVER.md](HOME_SERVER.md).

JobKibar tient sur un seul serveur (VPS). Rien n'est déployé automatiquement : chaque mise à jour est lancée à la main.

```text
Internet ── 443 ── web (Caddy : HTTPS, administration) ── /api ── api (Spring Boot) ── postgres
                                                                                          │
                                         stockage S3 d'un autre fournisseur ── chiffré ── backup
```

Seuls les ports 80 et 443 sont ouverts par JobKibar. La base n'est pas joignable d'Internet.

## 1. À réunir

| Élément | Minimum |
|---|---|
| VPS | 2 vCPU, 4 Go de mémoire, 40 Go de disque, Ubuntu 24.04 LTS, une adresse IPv4 et l'accès root |
| Nom de domaine | Un enregistrement DNS de type **A** vers l'adresse IPv4 du VPS, par exemple `admin.mondomaine.com` |
| Stockage S3 | Chez un fournisseur **différent** du VPS : un bucket privé et une clé limitée à ce bucket |

Ne pas créer d'enregistrement DNS **AAAA** (IPv6) : JobKibar n'écoute qu'en IPv4.

Avec Backblaze B2, choisir pour le bucket la règle de cycle de vie « Keep only the last version of the file », sinon les
sauvegardes supprimées continuent d'occuper de la place.

Les PDF des avis demandent un **second** bucket privé, avec sa propre clé limitée à ce bucket (lecture et écriture). Chez
Backblaze B2, y garder la règle par défaut, « Keep all versions » : un fichier effacé par erreur reste récupérable.

## 2. Préparer le serveur

### Clé SSH, depuis Windows (PowerShell)

```powershell
ssh-keygen -t ed25519                              # accepter l'emplacement, choisir une phrase secrète
Get-Content $env:USERPROFILE\.ssh\id_ed25519.pub   # clé publique à donner au fournisseur à la commande
ssh ubuntu@ADRESSE_IP                              # utilisateur « ubuntu » ou « root » selon le fournisseur
```

Toutes les commandes qui suivent se tapent sur le serveur, dans cette fenêtre.

### Mises à jour, pare-feu et mémoire d'échange

```bash
sudo apt update && sudo apt full-upgrade -y
sudo apt install -y ca-certificates curl git ufw unattended-upgrades
sudo dpkg-reconfigure -plow unattended-upgrades    # répondre « Yes »

sudo ufw allow OpenSSH
sudo ufw allow 80/tcp
sudo ufw allow 443/tcp
sudo ufw enable

sudo fallocate -l 2G /swapfile && sudo chmod 600 /swapfile && sudo mkswap /swapfile && sudo swapon /swapfile
echo '/swapfile none swap sw 0 0' | sudo tee -a /etc/fstab
```

### Connexion par clé seulement

Vérifier d'abord, dans une **seconde** fenêtre PowerShell, que la connexion par clé fonctionne. Sinon, l'accès au serveur
serait perdu.

```bash
echo 'PasswordAuthentication no' | sudo tee /etc/ssh/sshd_config.d/00-jobkibar.conf
sudo sshd -t && sudo systemctl restart ssh
```

### Docker

Dépôt officiel de Docker ([documentation](https://docs.docker.com/engine/install/ubuntu/)) :

```bash
sudo install -m 0755 -d /etc/apt/keyrings
sudo curl -fsSL https://download.docker.com/linux/ubuntu/gpg -o /etc/apt/keyrings/docker.asc
echo "deb [arch=$(dpkg --print-architecture) signed-by=/etc/apt/keyrings/docker.asc] https://download.docker.com/linux/ubuntu $(. /etc/os-release && echo $VERSION_CODENAME) stable" | sudo tee /etc/apt/sources.list.d/docker.list
sudo apt update && sudo apt install -y docker-ce docker-ce-cli containerd.io docker-buildx-plugin docker-compose-plugin
sudo usermod -aG docker $USER
exit
```

Se reconnecter pour que l'ajout au groupe `docker` prenne effet. Docker contourne `ufw` pour les ports qu'il publie :
ne jamais ajouter de ligne `ports` à `postgres` ou à `api`.

## 3. Installer JobKibar

```bash
git clone https://github.com/BSidiki/JobKibar.git
cd JobKibar/infrastructure/production
sh init-env.sh
nano .env
```

`init-env.sh` tire tous les secrets au hasard. Il reste à remplir dans `.env` :

| Variable | Valeur |
|---|---|
| `JOBKIBAR_DOMAIN` | Le nom de domaine, sans `https://` |
| `JOBKIBAR_BOOTSTRAP_ADMIN_EMAIL` | E-mail du premier administrateur |
| `BACKUP_REPOSITORY` | `s3:https://ADRESSE_DU_FOURNISSEUR/NOM_DU_BUCKET/jobkibar` |
| `BACKUP_S3_KEY_ID`, `BACKUP_S3_SECRET` | Clé d'accès au bucket |
| `JOBKIBAR_STORAGE_ENDPOINT`, `_REGION`, `_BUCKET`, `_ACCESS_KEY`, `_SECRET_KEY` | Bucket des PDF ; tout vide : l'administration fonctionne sans PDF |
| `JOBKIBAR_MAIL_HOST`, `_USERNAME`, `_PASSWORD`, `_FROM` | Envoi d'e-mails (section 7) ; `_HOST` vide : ni vérification d'adresse, ni mot de passe oublié |

Noter dans un gestionnaire de mots de passe, **hors du serveur** :

- `JOBKIBAR_BOOTSTRAP_ADMIN_PASSWORD`, le mot de passe du premier administrateur, à changer dès la première connexion ;
- `BACKUP_PASSWORD`, `BACKUP_REPOSITORY` et la clé S3. Sans `BACKUP_PASSWORD`, **aucune sauvegarde n'est lisible**.

Vérifier que le domaine désigne le serveur, puis démarrer. La première fois, compter plusieurs minutes de compilation :

```bash
getent ahostsv4 admin.mondomaine.com      # doit afficher l'adresse IPv4 du VPS
sh deploy.sh
```

`api`, `backup` et `postgres` doivent être `healthy`. Caddy obtient alors le certificat HTTPS tout seul, et le renouvelle.

## 4. Vérifier

1. Ouvrir `https://DOMAINE`, se connecter avec le premier administrateur et changer son mot de passe dans **Mon compte**.
   Créer aussi un second super administrateur dans **Comptes** : lui seul pourra vous dépanner si vous oubliez le vôtre.
2. Vider `JOBKIBAR_BOOTSTRAP_ADMIN_PASSWORD` dans `.env`, puis lancer `docker compose up -d`.
3. Lancer `sh restore.sh verify` : la première sauvegarde doit être restaurable.
4. Surveiller `https://DOMAINE/api/v1/health` avec un service externe : 200 si tout va bien, 503 sinon.

Pour ouvrir la collecte assistée, mettre dans `JOBKIBAR_COLLECTOR_KEY` le résultat de `openssl rand -hex 32`, puis lancer
`docker compose up -d`. Voir [COLLECTION.md](../development/COLLECTION.md).

## 5. Mettre à jour

```bash
cd ~/JobKibar && git pull --ff-only
cd infrastructure/production && sh deploy.sh
```

`deploy.sh` compile, sauvegarde la base, puis remplace les services, avec une courte coupure, le temps que l'API
redémarre. Si la sauvegarde échoue, rien n'est remplacé. N'installer que des versions dont `mvnw clean verify` a réussi.

Pour revenir en arrière : `git checkout IDENTIFIANT_DU_COMMIT` puis `sh deploy.sh`. Une migration de base ne s'annule pas :
si la version retirée en contenait une, restaurer aussi la sauvegarde faite avant la mise à jour.

Une fois par mois : `sudo apt update && sudo apt upgrade`, puis `sudo reboot` si demandé. Les services redémarrent seuls.

## 6. Sauvegardes

Chaque nuit à 2 h (UTC, heure de Ouagadougou), la base est exportée, chiffrée, puis envoyée chez le fournisseur S3. On garde
les 10 dernières sauvegardes, puis une par jour sur 7 jours, une par semaine sur 4 semaines et une par mois sur 12 mois. Si le serveur était éteint
ou hors ligne à 2 h, la sauvegarde est rattrapée dans les deux heures qui suivent son retour.

```bash
docker compose ps backup                          # unhealthy : aucune sauvegarde réussie depuis 26 heures
docker compose logs --tail 50 backup
docker compose exec backup backup.sh              # sauvegarder maintenant
docker compose exec backup restic snapshots       # lister
```

Les PDF ne sont pas dans cette sauvegarde : ils sont déjà hors du VPS, dans leur propre bucket, et l'API n'en efface jamais.

**Tester la restauration chaque mois**, sans toucher aux données en ligne :

```bash
sh restore.sh verify
```

**Revenir à une sauvegarde**, la dernière ou celle dont on donne l'identifiant :

```bash
sh restore.sh replace
sh restore.sh replace b4a3fcfc
```

La base remplacée est conservée sous le nom `jobkibar_avant_DATE`. L'effacer une fois le résultat vérifié :
`docker compose exec postgres dropdb -U postgres NOM`.

**Serveur perdu** : refaire les étapes 2 et 3 sur un nouveau VPS, en remettant dans `.env` les anciennes valeurs
`BACKUP_*`, puis lancer aussitôt `sh restore.sh replace`. Modifier enfin l'enregistrement DNS.

## 7. E-mails des candidats

Les codes de vérification et de mot de passe oublié, et les alertes, partent par [Brevo](https://www.brevo.com/), dont l'offre gratuite envoie
300 e-mails par jour. Dans Brevo :

1. Créer le compte, puis ouvrir **Settings > Senders, Domains, IPs > Domains** et ajouter le domaine. Une adresse Gmail ou
   Yahoo ne convient pas : elle ne peut pas être authentifiée.
2. Ajouter chez le vendeur du domaine les enregistrements DNS affichés (code Brevo, DKIM, DMARC). Ils peuvent mettre
   48 heures à être reconnus.
3. Dans **SMTP & API**, onglet **SMTP**, relever l'identifiant et créer une **clé SMTP**.

Dans `.env` :

```bash
JOBKIBAR_MAIL_HOST=smtp-relay.brevo.com
JOBKIBAR_MAIL_USERNAME=IDENTIFIANT_SMTP
JOBKIBAR_MAIL_PASSWORD=CLE_SMTP
JOBKIBAR_MAIL_FROM=ne-pas-repondre@mondomaine.com
```

Lancer `docker compose up -d`, puis demander un code depuis l'application avec sa propre adresse. En cas d'échec,
`docker compose logs api` donne la réponse de Brevo. « SMTP account is not yet activated » : demander l'activation au
support de Brevo, en décrivant ces e-mails.

Les alertes partent le matin, à partir de 7 h 05 UTC, dans la limite de `JOBKIBAR_ALERTS_DAILY_LIMIT` e-mails par jour (200 par
défaut), pour laisser aux codes une part du quota. Au-delà, les candidats restants sont servis en premier le lendemain et
`docker compose logs api` l'indique : il est alors temps de prendre une offre plus large et de relever cette limite.

Un autre fournisseur SMTP se configure de la même façon. La connexion doit être chiffrée : port 587 (STARTTLS) ou 465.

## 8. Mot de passe d'un administrateur oublié

Un super administrateur remet un mot de passe provisoire depuis la page **Comptes**. Si plus aucun super administrateur ne
peut se connecter, retirer ce rôle à tous les comptes, puis en créer un nouveau comme au premier démarrage :

```bash
docker compose exec postgres sh -c 'psql -U postgres -d "$JOBKIBAR_DB_NAME" -c "delete from app_user_role where role_id = (select id from app_role where code = '"'SUPER_ADMIN'"')"'
```

1. Mettre dans `.env` `JOBKIBAR_BOOTSTRAP_ADMIN_EMAIL`, avec une adresse **qu'aucun compte n'utilise**, et
   `JOBKIBAR_BOOTSTRAP_ADMIN_PASSWORD`, puis lancer `docker compose up -d`.
2. Se connecter avec ce compte et, dans **Comptes**, rendre son rôle à l'ancien compte et lui remettre un mot de passe
   provisoire.
3. Vider `JOBKIBAR_BOOTSTRAP_ADMIN_PASSWORD`, puis relancer `docker compose up -d`.

## 9. Dépannage

| Symptôme | Vérification |
|---|---|
| Le navigateur refuse le certificat | `docker compose logs web` : le DNS doit désigner le serveur, ports 80 et 443 ouverts, y compris chez le fournisseur |
| `api` reste `unhealthy` | `docker compose logs api` |
| `backup` est `unhealthy` | `docker compose logs backup` : adresse du dépôt, clé S3, `BACKUP_PASSWORD` |
| « Trop de tentatives de connexion » | Attendre 15 minutes, ou `docker compose restart api` |
| « Trop de requêtes depuis votre connexion » chez de vrais visiteurs | Ajouter `JOBKIBAR_PUBLIC_REQUESTS_PER_MINUTE=1200` (ou `JOBKIBAR_PUBLIC_DOWNLOADS_PER_MINUTE=240` pour les PDF) dans `.env`, puis `docker compose up -d` |
| Disque plein | `docker system df`, puis `docker image prune` et `docker builder prune` |

Ne **jamais** lancer `docker compose down --volumes` : cette option efface la base.

## Protections en place

- HTTPS obligatoire (HSTS), politique `Content-Security-Policy` sans script externe ni en ligne.
- Swagger et les routes techniques (`/actuator`) ne sont pas exposés.
- Conteneurs `web` et `api` sans privilège, en lecture seule ; l'API ne s'exécute pas en root.
- [Limitation des connexions](../architecture/BACKEND.md#tentatives-de-connexion),
  [de la consultation publique](../architecture/BACKEND.md#consultation-publique) et
  [des dépôts de la collecte](../development/COLLECTION.md#règles-appliquées-par-lapi).
- [Journal des actions](../architecture/BACKEND.md#journal-des-actions) des administrateurs, dans l'administration.

## Pas encore en place

- Paiement en ligne de Premium : laisser `JOBKIBAR_PAYMENT_PROVIDER` vide tant qu'aucun prestataire réel n'est intégré. La page
  `https://DOMAINE/premium/` vend par dépôt direct dès qu'un numéro est ajouté dans l'administration, **Numéros de dépôt**. Sans
  numéro, elle annonce que l'achat n'est pas ouvert.
- Lettres de motivation, relecture du CV et entretiens simulés : laisser `JOBKIBAR_AI_PROVIDER` vide avant d'avoir la réponse de la CIL sur l'envoi de textes de CV à
  l'étranger, et celle d'Anthropic sur l'usage des crédits du forfait Max pour une application vendue. Ensuite : `claude`, une clé
  réservée à JobKibar et une limite de dépense dans son espace de travail. Tant que c'est vide, rien ne les annonce.
- Seconde copie des PDF, si le fournisseur de leur bucket venait à les perdre.
- Alerte automatique en cas d'échec de sauvegarde : seul l'état `unhealthy` le signale.
- Protection des sauvegardes contre un serveur piraté : la clé S3 du serveur permet aussi de les effacer.
- Environnement STAGING distinct, prévu par [DECISIONS.md](../architecture/DECISIONS.md).
