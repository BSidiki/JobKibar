# Décisions d'architecture — JobKibar

**Statut :** validé pour la V1  
**Version :** 1.0

## 1. Architecture générale

JobKibar démarre avec un backend en monolithe modulaire. Les modules sont séparés par domaine métier, mais livrés dans une seule application Spring Boot et une seule base PostgreSQL. Les microservices ne seront envisagés qu'en présence d'un besoin mesuré.

```text
Flutter Android ─┐
                 ├── HTTPS ── Spring Boot REST API ── PostgreSQL
Angular Admin ───┘                         ├────────── Stockage S3
                                           ├────────── Agrégateur Mobile Money
                                           └────────── Firebase / services externes
```

## 2. Stack retenue

| Composant | Décision |
|---|---|
| Mobile | Flutter / Dart |
| Administration | Angular standalone / TypeScript |
| Backend | Java 21 / Spring Boot 4.x (3.x avant le 28/12/2026) |
| API | REST JSON / OpenAPI |
| Persistance | Spring Data JPA / Hibernate |
| Base | PostgreSQL 17 |
| Schéma | Flyway |
| Validation | Jakarta Bean Validation |
| Sécurité | Spring Security, access/refresh tokens |
| Stockage | Objet compatible S3 |
| Notifications | Firebase Cloud Messaging |
| Paiement | Adaptateur d'agrégateur Mobile Money |
| Conteneurs | Docker |
| Hébergement | Cloud / VPS Linux |

Les versions correctives exactes et les versions des dépendances seront fixées au début du développement. Éviter les tags `latest` en production.

## 3. Modules backend

- `identity` : comptes, authentification, rôles et permissions.
- `reference` : pays, catégories, organismes et sources.
- `recruitment` : avis, recherche, filtres et workflow de publication.
- `collection` : détection de nouveaux avis, extraction et dédoublonnage.
- `document` : métadonnées, validation de fichiers et intégration S3.
- `translation` : contenus FR/EN.
- `notification` : préférences, historique et notifications push.
- `subscription` : formules et périodes Premium.
- `payment` : transactions, adaptateur fournisseur et webhooks.
- `advertising` : campagnes directes, emplacements et événements.
- `moderation` : signalements et traitement.
- `reporting` : indicateurs et tableaux de bord.
- `audit` : journal des opérations sensibles.

Les modules doivent communiquer par des services/interfaces métier. Éviter les accès directs aux repositories d'un autre module.

## 4. Décisions fonctionnelles structurantes

| Sujet | Décision |
|---|---|
| Pays | Burkina Faso, Mali, Niger |
| Pays sélectionnés à l'ouverture | Tous les trois |
| Consultation | Libre, sans compte |
| Publication | Administrateurs habilités seulement |
| Validation | Un administrateur habilité suffit |
| Collecte | Assistée, publication manuelle après vérification |
| Modèle économique | Freemium |
| Publicités | AdMob + campagnes directes dès la V1 |
| Premium | Sans publicité, alertes/recherches avancées |
| Vente de Premium | Sur le site web de JobKibar (décidé le 29/12/2026) et dans l'application distribuée hors de Google Play (maquette du 30/12/2026) ; jamais dans la version Google Play |
| Paiement | Agrégateur Mobile Money couvrant les trois pays ; en attendant, dépôt direct (Orange Money, Moov Money, Coris Money, Wave) vérifié par un administrateur, avec des codes USSD réglables (décidé le 30/12/2026) |
| Aide par intelligence artificielle | Claude Haiku, payé par les crédits d'API du forfait Max ; OVHcloud en secours (décidé le 30/12/2026). Prestataire remplaçable |
| Langues | Français et anglais |
| Stockage | Objet S3-compatible |
| Administration | Web uniquement |
| Hébergement | Cloud / VPS |

## 5. Principes de sécurité et d'intégrité

1. La validation humaine est obligatoire avant publication.
2. Un avis publié conserve sa source et son document original.
3. Aucune donnée de recrutement manquante n'est supposée ou inventée.
4. Le serveur décide de l'accès Premium ; l'état local de l'application ne fait pas foi.
5. Les webhooks sont authentifiés, vérifiés et idempotents.
6. La référence interne, le montant, la devise et le statut du paiement sont vérifiés côté serveur.
7. Les documents transitent par le backend ou des URL présignées limitées dans le temps ; aucune clé S3 n'est embarquée dans les clients.
8. Les données techniques sont horodatées en UTC.
9. Les montants utilisent `BigDecimal` en Java et un type numérique exact en base.
10. Les actions administratives et transitions de statut sont auditées.

## 6. Stockage documentaire

PostgreSQL conserve les métadonnées : nom original, clé objet, MIME détecté, taille, SHA-256, date et type documentaire. Le binaire est stocké dans S3. Les clés d'objet sont générées par le serveur et ne reprennent pas directement les noms de fichiers soumis.

Le fournisseur S3 reste à choisir après comparaison du coût, de la disponibilité, de la résidence des données, des frais de sortie et des mécanismes de sauvegarde.

## 7. Paiement

Le backend expose une interface `MobileMoneyProvider` indépendante du fournisseur. L'intégration concrète ne sera activée qu'après vérification contractuelle de la couverture Burkina Faso, Mali et Niger, des opérateurs disponibles, des paiements XOF, des webhooks, de la sandbox et des remboursements.

Tant qu'aucun prestataire n'est sous contrat, la personne fait un dépôt direct, par code USSD ou sur un numéro, puis envoie la référence de sa transaction et une capture. Un administrateur le compare au relevé de l'opérateur avant d'ouvrir l'abonnement. Le prestataire remplacera cette étape sans changer les abonnements.

Un simulateur/sandbox sera utilisé pendant le développement. Aucun abonnement Premium n'est activé à partir du seul retour du client mobile.

## 8. Hébergement et exploitation

Les environnements DEV, STAGING et PROD sont séparés : bases, buckets, secrets et clés d'intégration distincts. PostgreSQL n'est pas exposé directement à Internet. Les sauvegardes sont conservées hors du VPS et les restaurations sont testées.
