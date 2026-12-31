# Héberger JobKibar sur un PC, pour les essais

Solution provisoire, avant le VPS de [PRODUCTION.md](PRODUCTION.md). Le PC fait tourner JobKibar, et un **tunnel Cloudflare**
gratuit le relie à `https://jobkibar.com`. Le tunnel part du PC : ni adresse IP fixe, ni port à ouvrir sur la box.

```text
Visiteur ── HTTPS ── Cloudflare ══ tunnel chiffré ══ PC : tunnel ── web (Caddy) ── api ── postgres
                                                                                        backup ── stockage S3
```

À savoir avant de commencer :

- Une coupure de courant ou d'Internet arrête JobKibar pour tout le monde. Ne pas ouvrir au public ni encaisser de vrais
  paiements avant le passage au VPS.
- Cloudflare déchiffre le trafic pour le relayer : mots de passe et données des candidats y transitent.
- Personne ne peut joindre JobKibar par le réseau local : tout passe par `https://jobkibar.com`, même depuis le PC.

Remplacer partout `jobkibar.com` si le domaine est différent.

## 1. Vérifier le PC

```bash
cat /etc/os-release; uname -m; free -h; df -h /
```

| Élément | Minimum |
|---|---|
| Système | Ubuntu 22.04 ou plus récent, ou Debian 12 ou plus récent |
| Processeur | `x86_64`, 2 cœurs |
| Mémoire | 4 Go |
| Disque libre | 25 Go |
| Réseau | Câble Ethernet de préférence |

Si le PC contient déjà des données ou des services, les sauvegarder d'abord.

## 2. Relier le domaine à Cloudflare

À faire en premier : la prise en compte peut demander jusqu'à 48 heures.

1. Créer un compte gratuit sur [dash.cloudflare.com](https://dash.cloudflare.com/sign-up) et activer la double authentification.
2. **Domains > Onboard a domain** : saisir `jobkibar.com`, choisir l'offre **Free**.
3. Dans la liste des enregistrements DNS trouvés, supprimer ceux de type A, AAAA et CNAME pour `jobkibar.com` et `www` : ils mènent à la page
   d'attente du vendeur et empêcheraient de créer l'adresse du tunnel.
   **Garder** les enregistrements **MX** et **TXT**, ainsi que les CNAME d'autres noms : ils font fonctionner la messagerie du
   domaine (Zimbra chez OVHcloud). Si aucun MX n'apparaît, recopier ceux de la **Zone DNS** d'OVHcloud avant de continuer.
4. Noter les **deux serveurs DNS** que Cloudflare attribue.
5. Chez OVHcloud, **Web Cloud > Domaines & DNS > Portefeuille**, ouvrir le domaine :
   - désactiver d'abord **DNSSEC** s'il est actif, sinon le domaine peut devenir injoignable ;
   - puis **Modifier les serveurs DNS > Utiliser mes propres DNS**, saisir les deux serveurs de Cloudflare et appliquer
     ([aide OVHcloud](https://docs.ovhcloud.com/fr/guides/web-cloud/domains/dns-server-edit)).
6. Attendre que Cloudflare affiche le domaine comme **Active**.

Ensuite, dans les réglages de sécurité du domaine chez Cloudflare :

- désactiver **Email Address Obfuscation**, qui modifie les pages et y ajoute un script ;
- laisser **Bot Fight Mode** désactivé : il pourrait bloquer l'application Android.

Désormais, tous les enregistrements DNS, dont ceux de Brevo, s'ajoutent chez Cloudflare et non chez OVHcloud.

## 3. Créer le tunnel

1. Dans Cloudflare, **Networking > Tunnels > Create Tunnel**, nom `jobkibar`.
2. Cloudflare affiche une commande d'installation. **Ne pas l'exécuter** : copier seulement le jeton, la longue suite de
   caractères qui commence par `eyJ`. C'est un secret : quiconque l'a peut recevoir le trafic du domaine.
3. Une fois le domaine actif, dans le tunnel, **Add route > Published application** :
   - sous-domaine : laisser **vide** ; domaine : `jobkibar.com` ;
   - Service URL : `http://web:80`, exactement. `web` est le nom du conteneur, et non une adresse à remplacer.

## 4. Préparer le PC

### Pare-feu et mises à jour

Si le PC sert déjà à autre chose, relever d'abord ses services avec `sudo ss -tlnp`. `ufw` bloque toute connexion entrante non
autorisée : ajouter une règle `sudo ufw allow <port>/tcp` pour chaque service à garder joignable, dont SSH s'il n'est pas sur le port 22.

```bash
sudo apt update && sudo apt full-upgrade -y
sudo apt install -y ca-certificates curl git openssl ufw unattended-upgrades
sudo dpkg-reconfigure -plow unattended-upgrades    # répondre « Yes »
sudo ufw allow OpenSSH                             # seulement si vous administrez le PC à distance, sur votre réseau
sudo ufw enable
```

Ne rediriger **aucun** port de la box vers ce PC.

### Ne jamais se mettre en veille

```bash
sudo systemctl mask sleep.target suspend.target hibernate.target hybrid-sleep.target
```

Sur un portable, garder l'écran ouvert, ou ignorer sa fermeture :

```bash
sudo mkdir -p /etc/systemd/logind.conf.d
printf '[Login]\nHandleLidSwitch=ignore\nHandleLidSwitchExternalPower=ignore\n' | sudo tee /etc/systemd/logind.conf.d/jobkibar.conf
sudo reboot
```

Dans le BIOS, activer si possible l'option « Restore on AC Power Loss » : le PC se rallume seul quand le courant revient.
JobKibar redémarre alors sans intervention. Un onduleur évite les arrêts brutaux.

### Docker

Si `docker compose version` et `docker buildx version` répondent déjà, garder ce Docker et passer à l'étape 5 : le remplacer
arrêterait les conteneurs en place.

```bash
. /etc/os-release
sudo install -m 0755 -d /etc/apt/keyrings
sudo curl -fsSL https://download.docker.com/linux/$ID/gpg -o /etc/apt/keyrings/docker.asc
echo "deb [arch=$(dpkg --print-architecture) signed-by=/etc/apt/keyrings/docker.asc] https://download.docker.com/linux/$ID $VERSION_CODENAME stable" | sudo tee /etc/apt/sources.list.d/docker.list
sudo apt update && sudo apt install -y docker-ce docker-ce-cli containerd.io docker-buildx-plugin docker-compose-plugin
sudo systemctl enable docker
sudo usermod -aG docker $USER
```

Fermer la session puis la rouvrir. `docker run --rm hello-world` doit afficher « Hello from Docker! ».

## 5. Installer JobKibar

Créer d'abord le stockage des sauvegardes, comme indiqué dans [PRODUCTION.md](PRODUCTION.md#1-à-réunir). Il est obligatoire :
le disque d'un PC peut tomber en panne. Puis :

```bash
git clone https://github.com/BSidiki/JobKibar.git
cd JobKibar/infrastructure/production
sh init-env.sh tunnel
nano .env
```

Remplir dans `.env` :

| Variable | Valeur |
|---|---|
| `JOBKIBAR_DOMAIN` | `jobkibar.com`, sans `https://` |
| `CLOUDFLARE_TUNNEL_TOKEN` | Le jeton de l'étape 3 |
| `JOBKIBAR_BOOTSTRAP_ADMIN_EMAIL` | E-mail du premier administrateur |
| `BACKUP_REPOSITORY`, `BACKUP_S3_KEY_ID`, `BACKUP_S3_SECRET` | Stockage des sauvegardes |

Le reste est facultatif pour les premiers essais : PDF (`JOBKIBAR_STORAGE_*`) et e-mails (`JOBKIBAR_MAIL_*`,
[section 7](PRODUCTION.md#7-e-mails-des-candidats)). Laisser **vides** `JOBKIBAR_PAYMENT_PROVIDER` et `JOBKIBAR_AI_PROVIDER` :
le paiement en ligne et l'aide par intelligence artificielle restent fermés.

Copier le fichier `.env` entier dans un gestionnaire de mots de passe, **hors du PC**. Sans `BACKUP_PASSWORD`, aucune sauvegarde n'est
lisible. Ne jamais l'envoyer par messagerie.

```bash
sh deploy.sh
```

La première fois, compter plusieurs minutes de téléchargement et de compilation. À la fin, `api`, `backup`, `postgres` et
`tunnel` doivent être `healthy`.

## 6. Vérifier

1. Avec un téléphone **en données mobiles, sans Wi-Fi**, ouvrir `https://jobkibar.com/api/v1/health` : `{"status":"UP"}`.
2. Suivre les vérifications de [PRODUCTION.md](PRODUCTION.md#4-vérifier) : connexion, changement du mot de passe, second
   administrateur, test de restauration.
3. Débrancher puis rebrancher le PC : JobKibar doit revenir seul après quelques minutes.

L'application Android doit être construite avec cette adresse :
`--dart-define=JOBKIBAR_API_URL=https://jobkibar.com` ([MOBILE_SETUP.md](../development/MOBILE_SETUP.md)).

Mises à jour, sauvegardes et restaurations se font comme sur un VPS : [PRODUCTION.md](PRODUCTION.md#5-mettre-à-jour). Une
sauvegarde manquée parce que le PC était éteint est rattrapée dans les deux heures qui suivent son retour.

## 7. Passer au VPS

L'adresse `jobkibar.com` ne change pas, et l'application Android n'est pas à reconstruire.

1. Préparer le VPS : [PRODUCTION.md, étape 2](PRODUCTION.md#2-préparer-le-serveur).
2. Y copier JobKibar et le fichier `.env` du PC, sans rien y changer.
3. Sur le PC, dans `infrastructure/production` :

   ```bash
   docker compose stop tunnel web api           # plus personne ne peut écrire
   docker compose exec backup backup.sh         # attendre « Sauvegarde réussie. »
   docker compose down
   ```

   Ne **jamais** laisser le PC et le VPS allumés avec le même jeton : Cloudflare répartirait les visiteurs entre deux bases
   différentes. Ne pas ajouter `--volumes` : le PC garde ainsi une copie.
4. Sur le VPS : `sh deploy.sh`, puis aussitôt `sh restore.sh replace`.

Le VPS peut garder le tunnel. Pour s'en passer ensuite : remettre `#` devant `COMPOSE_FILE` dans `.env`, supprimer la route du tunnel et créer
chez Cloudflare un enregistrement **A** vers le VPS, en mode **DNS only** (nuage gris), puis relancer `sh deploy.sh`. Avec le nuage
orange, JobKibar verrait l'adresse de Cloudflare à la place de celle des visiteurs, et ses limites les bloqueraient ensemble.

## 8. Dépannage

| Symptôme | Vérification |
|---|---|
| `tunnel` redémarre ou est `unhealthy` | `docker compose logs --tail 30 tunnel`. « token is not valid » : recopier le jeton entier dans `.env`, puis `docker compose up -d`. Sinon, Internet est coupé ou la box bloque le port 7844 en sortie |
| Erreur Cloudflare 1033 | Le tunnel n'est pas connecté : PC éteint, ou ligne précédente |
| Erreur Cloudflare 502 | `docker compose ps` : `web` doit tourner. La route doit pointer vers `http://web:80` |
| Page blanche, sans erreur | `JOBKIBAR_DOMAIN` ne correspond pas à l'adresse ouverte |
| Page du vendeur du domaine | Les serveurs DNS ne sont pas encore changés, ou un ancien enregistrement A reste chez Cloudflare |
| `api` reste `unhealthy` | `docker compose logs --tail 50 api`, puis `free -h` : la mémoire est peut-être insuffisante |

Autres cas : [PRODUCTION.md](PRODUCTION.md#9-dépannage).
