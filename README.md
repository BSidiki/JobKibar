# JobKibar

**Toutes les opportunités professionnelles de l'AES au même endroit.**

JobKibar centralise les avis de recrutement vérifiables de l'espace AES : Burkina Faso, Mali et Niger.

## Objectifs

- Centraliser les avis de recrutement provenant de sources vérifiables.
- Permettre une consultation publique sans création de compte.
- Proposer recherche et filtres par pays, organisme, catégorie et critères disponibles.
- Conserver les documents originaux et afficher clairement leur source.
- Permettre une collecte assistée, avec validation humaine obligatoire avant publication.
- Proposer une expérience français / anglais.
- Financer le service par AdMob, les campagnes directes et les abonnements Premium facultatifs.

## Périmètre V1

| Domaine | Choix |
|---|---|
| Application candidat | Flutter / Android |
| Administration | Angular standalone / Web uniquement |
| Backend | Spring Boot 4.x / Java 21 / API REST |
| Base de données | PostgreSQL 17 |
| Migrations | Flyway |
| Stockage fichiers | Stockage objet compatible S3 |
| Notifications | Firebase Cloud Messaging |
| Paiement | Agrégateur Mobile Money couvrant les trois pays, à sélectionner |
| Publicité | Google AdMob + campagnes directes |
| Hébergement | Cloud / VPS Linux |
| Architecture backend | Monolithe modulaire |
| Langues | Français et anglais |

## Décisions fonctionnelles

- Les trois pays (Burkina Faso, Mali, Niger) sont sélectionnés par défaut.
- La consultation des avis est libre, sans compte.
- Un compte est nécessaire pour les favoris, les recherches enregistrées, les alertes personnalisées et Premium.
- Seuls les administrateurs habilités peuvent gérer et publier les avis.
- Un seul administrateur habilité suffit à vérifier et publier un avis (`single`).
- La collecte est assistée : aucune publication automatique.
- Premium supprime toutes les publicités et active les fonctionnalités avancées définies dans les spécifications.
- Un paiement en attente ne donne jamais accès à Premium.

## Structure du dépôt

```text
JobKibar/
├── backend/                 # API Spring Boot
├── mobile/                  # Application Flutter Android
├── admin-web/               # Administration Angular
├── infrastructure/          # Docker, reverse proxy et déploiement
├── docs/                    # Conception, décisions et procédures
├── .github/workflows/       # CI GitHub Actions
├── .editorconfig
├── .gitignore
└── README.md
```

## Documents de référence

- [Décisions d'architecture](docs/architecture/DECISIONS.md)
- [Architecture de l'administration web](docs/architecture/ADMIN_WEB.md)
- [Architecture de l'application Android](docs/architecture/MOBILE.md)
- [Installation locale](docs/development/LOCAL_SETUP.md)
- [Application Android sous Windows](docs/development/MOBILE_SETUP.md)
- [Publicités Google AdMob](docs/development/ADMOB.md)
- [Mise en ligne](docs/deployment/PRODUCTION.md)
- [Essais sur un PC avec un tunnel Cloudflare](docs/deployment/HOME_SERVER.md)
- [Plan de développement](docs/plan/ROADMAP.md)
- [Spécification MVP](docs/specifications/MVP.md)
- [Conventions de contribution](docs/CONTRIBUTING.md)

## Règles non négociables

1. Aucun avis ne peut être publié sans validation humaine.
2. Tout avis publié doit conserver une source vérifiable.
3. Les informations absentes de la source ne doivent jamais être inventées.
4. Le document original reste conservé lorsqu'une traduction existe.
5. Un paiement en attente ne donne aucun droit Premium.
6. Les webhooks de paiement doivent être authentifiés et idempotents.
7. Les secrets et clés d'intégration ne doivent jamais être versionnés.
8. Les autorisations sont appliquées côté backend ; les guards Angular ne sont pas une barrière de sécurité.

## Statut

Le backend (référentiels, authentification, avis de recrutement) et une première administration web (connexion, saisie,
vérification et publication des avis) sont en place. L'application Android permet la consultation sans compte : recherche,
filtres, détail des avis, lecture des PDF d'origine et signalement d'une information incorrecte. Un avis peut être traduit
en français ou en anglais par un administrateur. Un candidat peut créer un compte pour garder ses avis favoris,
vérifier son adresse et remplacer un mot de passe oublié avec un code reçu par e-mail,
enregistrer ses recherches et recevoir par e-mail les nouveaux avis qui y répondent.
