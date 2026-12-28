# jobkibar-admin

Interface d'administration de JobKibar : Angular 22, TypeScript, sans bibliothèque de composants.

## Démarrage rapide (PowerShell)

Prérequis : Node.js 24 LTS et l'API démarrée sur le port 8080 (voir
[LOCAL_SETUP.md](../docs/development/LOCAL_SETUP.md)).

```powershell
npm.cmd ci
npm.cmd start
```

Ouvrir <http://localhost:4200>.

## Commandes

| Commande | Rôle |
|---|---|
| `npm.cmd test` | Tests, une seule fois |
| `npm.cmd run test:watch` | Tests relancés à chaque modification |
| `npm.cmd run build` | Version de production dans `dist/jobkibar-admin/browser` |
| `npm.cmd run format` | Mise en forme du code |

L'organisation du code et les choix sont décrits dans [ADMIN_WEB.md](../docs/architecture/ADMIN_WEB.md).
