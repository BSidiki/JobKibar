# Architecture de l'administration web

Application Angular 22 (composants standalone, signaux, Reactive Forms) située dans `admin-web/`. Les versions exactes
sont fixées dans `package.json` et `package-lock.json`.

## Organisation

| Dossier de `src/app` | Contenu |
|---|---|
| `core` | Contrats de l'API, session, intercepteur, gardes, appels HTTP |
| `shared` | Éléments réutilisables : recherche avec suggestions, fenêtre de dialogue, erreurs de saisie |
| `layout` | En-tête, pages « accès refusé » et « introuvable » |
| `auth` | Connexion |
| `notices` | Liste, saisie, relecture et changements de statut des avis |

## Écrans

| Adresse | Rôle |
|---|---|
| `/connexion` | Connexion |
| `/avis` | Liste, filtres et tri, conservés dans l'adresse |
| `/avis/nouveau` | Saisie ; un organisme ou une source absents peuvent être ajoutés sans quitter la page |
| `/avis/:id` | Relecture, actions et historique |
| `/avis/:id/modifier` | Modification, aux statuts BROUILLON et A_VERIFIER |

## Règles

- Les droits et les transitions sont décidés par le backend. Les boutons affichés viennent de `allowedActions`.
- Chaque modification envoie la version relue. Si l'avis a changé entre-temps, l'API refuse et la page propose de recharger.
- Un champ laissé vide est envoyé à `null` : l'interface n'invente et ne préremplit aucune information.
- Le texte d'un avis est affiché tel quel, jamais interprété comme du HTML.
- Une source ajoutée depuis la saisie n'est pas autorisée pour la collecte assistée.

## Session

Les deux jetons sont gardés dans `localStorage`, pour que la session soit commune aux onglets. En contrepartie, un script
malveillant exécuté dans la page pourrait les lire : ne jamais insérer de HTML non maîtrisé ni de script tiers, et prévoir
une politique `Content-Security-Policy` stricte à la mise en ligne.

Un jeton de renouvellement ne sert qu'une fois. Un verrou commun aux onglets (Web Locks) garantit un seul renouvellement
à la fois. Il n'existe qu'en HTTPS ou sur `localhost`.

## Accès à l'API

Les appels utilisent des adresses relatives (`/api/v1/...`). En développement, `ng serve` les relaie vers le backend
(`proxy.conf.mjs`). En production, le reverse proxy devra servir l'administration et l'API sur la même origine et renvoyer
`index.html` pour toute adresse inconnue hors `/api`. Aucune configuration CORS n'est alors nécessaire.

## Pas encore en place

- Pages de gestion des organismes, sources, catégories et pays : seul l'ajout d'un organisme ou d'une source est possible.
- Gestion des comptes administrateurs et changement de mot de passe.
- Version anglaise de l'interface.
- Document original (PDF) d'un avis : il attend le choix du fournisseur S3.
