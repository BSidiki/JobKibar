# Conventions de contribution

## Branches

- `main` : branche stable, protégée autant que possible.
- `develop` : intégration continue de l'équipe, si le besoin le justifie.
- `feature/<ticket>-<description>` : nouvelle fonctionnalité.
- `fix/<ticket>-<description>` : correction.
- `hotfix/<description>` : correction urgente de production.

## Commits

Utiliser des messages lisibles, de préférence selon Conventional Commits :

- `feat: add public job search`
- `fix: prevent duplicate payment activation`
- `docs: update architecture decisions`
- `test: cover job publication workflow`
- `chore: configure CI pipeline`

## Pull requests

- Décrire le besoin et la solution.
- Lier l'issue concernée si elle existe.
- Ajouter les tests pertinents.
- Vérifier que le pipeline passe.
- Ne jamais inclure de secrets, données réelles de candidats ou fichiers de production.

## Qualité

- Backend : Java 21, packages `jakarta.*`, DTO dédiés, validation des entrées, tests unitaires et intégration.
- Mobile : Flutter stable figé, analyse Dart et tests.
- Admin : Angular standalone, TypeScript strict, Reactive Forms et tests.
- Base : migrations Flyway versionnées ; ne pas modifier une migration déjà appliquée sur un environnement partagé.

## Sécurité

- Aucune clé API, mot de passe, token, fichier `.env` ou clé privée dans Git.
- Utiliser `.env.example` avec des valeurs factices.
- Les contrôles d'accès sont toujours effectués côté serveur.
