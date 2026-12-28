# Feuille de route de développement — JobKibar V1

**Durée de planification :** 16 semaines indicatives.  
Le calendrier est une hypothèse de planification, à ajuster selon l'effectif, les disponibilités et les validations externes.

## Phase 0 — Cadrage (S1)

- Valider le périmètre du MVP, les règles métier et les rôles.
- Finaliser les maquettes essentielles et le MCD/MLD.
- Créer les projets et conventions de dépôt.
- Établir la liste initiale des sources officielles à surveiller.

**Livrable :** dossier de conception validé et backlog estimé.

## Phase 1 — Socle technique (S2–S3)

- Initialiser backend Spring Boot / Java 21.
- Configurer PostgreSQL 17 et Flyway.
- Créer la sécurité et les rôles de base.
- Configurer Docker et les environnements DEV/STAGING.
- Ajouter CI de compilation et tests.

**Livrable :** socle backend démarrable et vérifié par CI.

## Phase 2 — Avis et administration (S4–S6)

- Créer référentiels pays, organismes, catégories et sources.
- Implémenter avis et transitions de statut.
- Implémenter audit et historique.
- Intégrer stockage S3-compatible.
- Construire l'administration Angular : connexion, liste, formulaire, vérification et publication.

**Livrable :** un administrateur peut saisir, vérifier et publier un avis.

## Phase 3 — Application mobile (S7–S9)

- Construire l'application Flutter et la navigation.
- Accueil et sélection des trois pays.
- Recherche, filtres, pagination et détail d'avis.
- Téléchargement/consultation de documents.
- Internationalisation FR/EN.

**Livrable :** APK de recette permettant la consultation anonyme.

## Phase 4 — Monétisation (S10–S12)

- Formules et abonnements.
- Interface d'abstraction Mobile Money et sandbox.
- Vérification des webhooks et idempotence.
- AdMob et campagnes directes.
- Favoris et premières fonctionnalités Premium.

**Livrable :** parcours de paiement et publicité validés en environnement de test.

## Phase 5 — Notifications et collecte (S13–S14)

- Firebase Cloud Messaging et préférences.
- Alertes liées aux recherches enregistrées.
- Rappels de date limite.
- Collecte assistée sur un premier ensemble de sources autorisées.
- Détection des doublons potentiels.

**Livrable :** notifications et pipeline de collecte contrôlé par un humain.

## Phase 6 — Recette et lancement (S15–S16)

- Tests fonctionnels et non-régression.
- Tests sécurité et charge.
- Sauvegarde et exercice de restauration.
- Supervision et alertes.
- Recette métier, publication de l'APK et déploiement de production.

**Livrable :** V1 validée et procédure d'exploitation.

## Jalons d'acceptation

### J1 — Socle
- Backend démarre.
- PostgreSQL démarre.
- Flyway migre une base vierge.
- Authentification administrateur fonctionnelle.
- Tests CI réussis.

### J2 — Publication
- Création d'un brouillon.
- Validation par un administrateur habilité.
- Publication uniquement après validation.
- Historique et source conservés.

### J3 — Consultation
- Consultation sans compte.
- Filtres des trois pays.
- PDF accessible.
- Langue et original clairement identifiés.

### J4 — Paiement
- Paiement en attente sans Premium.
- Paiement confirmé vérifié côté serveur.
- Webhook répété sans double activation.
- Expiration Premium traitée automatiquement.

### J5 — Production
- Sauvegarde restaurable.
- Logs et métriques disponibles.
- Déploiement reproductible.
- Tests bloquants passés.

## Risques et dépendances externes

- L'agrégateur doit confirmer par écrit la couverture des trois pays et des opérateurs ciblés.
- Le fournisseur S3 doit être choisi après comparaison des coûts et contraintes de résidence.
- Les sources de recrutement doivent être identifiées et leur utilisation autorisée.
- L'accès aux services Firebase, AdMob et au compte de publication Android doit être préparé.
