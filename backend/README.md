# jobkibar-api

API REST de JobKibar : Java 21, Spring Boot 3.5, PostgreSQL 17, Flyway.

## Démarrage rapide (PowerShell)

Depuis la racine du dépôt, avec Docker Desktop lancé :

```powershell
Copy-Item .env.example .env      # puis remplacer les valeurs A_REMPLACER
docker compose --env-file .env -f infrastructure/docker-compose.yml up -d --wait
Set-Location backend
.\mvnw.cmd spring-boot:run
```

- API : <http://localhost:8080/api/v1/health>
- Swagger : <http://localhost:8080/swagger-ui.html>

Le guide complet, dont la création du premier administrateur, est dans
[LOCAL_SETUP.md](../docs/development/LOCAL_SETUP.md).

## Tests

```powershell
.\mvnw.cmd clean verify                 # tout ; Docker requis
.\mvnw.cmd clean verify "-DskipITs"     # tests unitaires seulement, sans Docker
```

Les classes `*Test` sont des tests unitaires, les classes `*IT` des tests d'intégration sur un vrai
PostgreSQL jetable. Rapports : `target/surefire-reports` et `target/failsafe-reports`.

## Documentation

- [Architecture du backend](../docs/architecture/BACKEND.md)
- [Installation locale et dépannage](../docs/development/LOCAL_SETUP.md)
- [Référence de l'API](../docs/development/API.md)
- [Collecte assistée](../docs/development/COLLECTION.md)
