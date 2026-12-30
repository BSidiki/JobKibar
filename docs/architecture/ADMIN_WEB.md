# Architecture de l'administration web

Application Angular 22 (composants standalone, signaux, Reactive Forms) située dans `admin-web/`. Les versions exactes
sont fixées dans `package.json` et `package-lock.json`.

## Organisation

| Dossier de `src/app` | Contenu |
|---|---|
| `core` | Contrats de l'API, session, intercepteur, gardes, appels HTTP |
| `shared` | Éléments réutilisables : icônes, logo, drapeaux, en-tête de page, pagination, graphiques, dialogue, erreurs de saisie |
| `layout` | Menu latéral, barre du haut, fil d'Ariane, pages « accès refusé » et « introuvable » |
| `dashboard` | Tableau de bord, page d'accueil de tous les rôles |
| `auth` | Connexion, compte de la personne connectée |
| `notices` | Liste, saisie, relecture et changements de statut des avis |
| `accounts` | Comptes administrateurs et présentation des trois rôles, réservés au SUPER_ADMIN |
| `candidates` | Comptes des candidats, réservés au SUPER_ADMIN |
| `settings` | Paramètres généraux, réservés au SUPER_ADMIN |
| `audit` | Journal d'audit, réservé au SUPER_ADMIN |
| `commercial` | Tableau de bord commercial, abonnements, paiements, statistiques, réservés au SUPER_ADMIN et à l'ADMIN_COMMERCIAL |
| `campaigns` | Annonceurs, campagnes publicitaires et emplacements, réservés au SUPER_ADMIN et à l'ADMIN_COMMERCIAL |
| `documents` | PDF d'un avis : ajout, retrait, téléchargement |
| `reports` | Liste des signalements, et leur traitement sur la page d'un avis |
| `premium` | Formules Premium, réservées au SUPER_ADMIN et à l'ADMIN_COMMERCIAL |
| `collection` | Vue d'ensemble de la collecte, revue des avis détectés, doublons |
| `references` | Listes, ajout, modification et désactivation des organismes, des sources et des catégories ; secteurs |

## Écrans

| Adresse | Rôle |
|---|---|
| `/connexion` | Connexion |
| `/tableau-de-bord` | Chiffres réels de la plateforme, offres publiées sur 6 mois, répartition par pays |
| `/avis` | Liste par statut, recherche, filtres et tri, conservés dans l'adresse |
| `/avis/nouveau` | Saisie en 4 étapes : informations, description, pièces jointes, publication ; un organisme ou une source absents peuvent être ajoutés sans quitter la page |
| `/avis/:id` | Relecture, doublons possibles, signalements, PDF d'origine, actions et historique |
| `/avis/:id/modifier` | Modification, aux statuts BROUILLON et A_VERIFIER |
| `/avis/:id/traduction` | Saisie de la traduction à côté du texte original |
| `/signalements` | Signalements des visiteurs, d'abord ceux en attente ; ils se traitent dans la liste ou sur la page de l'avis |
| `/collecte` | Chiffres des référentiels, avis collectés sur 6 mois, état des sources |
| `/collecte/import` | Coller une liste d'offres, la contrôler, puis créer un brouillon par offre |
| `/collecte/avis` | Avis déposés par la collecte ; l'avis choisi s'examine à côté de la liste |
| `/collecte/verification` | Les mêmes avis, étape par étape : extraction, vérification, validation |
| `/organismes`, `/sources` | Recherche, filtres, ajout, modification, désactivation et réactivation |
| `/categories`, `/secteurs` | Catégories de métiers, modifiables ; secteurs des organismes, en lecture seule |
| `/doublons` | Paires d'avis à comparer, puis à fusionner ou à garder toutes les deux |
| `/commercial` | Abonnés, paiements, campagnes et revenus d'une période |
| `/abonnements`, `/paiements` | Achats des candidats, en lecture seule ; export des paiements en CSV |
| `/depots` | Dépôts directs à comparer au relevé de l'opérateur, puis à valider ou à rejeter avec un motif : liste à gauche, demande choisie à droite |
| `/depots/numeros` | Numéros de dépôt et codes USSD par pays et opérateur ; modifiables par le SUPER_ADMIN seulement |
| `/statistiques` | Rapport d'une période, par rubrique, à exporter en CSV |
| `/campagnes/emplacements` | Les deux emplacements de l'application et leurs résultats sur 30 jours |
| `/campagnes`, `/campagnes/annonceurs` | Campagnes publicitaires, filtrées par état, et annonceurs |
| `/campagnes/nouvelle`, `/campagnes/:id/modifier` | Saisie d'une campagne |
| `/campagnes/:id` | Aperçu, image, mise en diffusion, suspension et résultats par jour |
| `/formules` | Formules Premium : prix, durée, mise en vente. `/premium` est la page d'achat des candidats, sur la même origine |
| `/comptes`, `/comptes/:id` | Comptes : création, rôles, mot de passe provisoire, désactivation, historique |
| `/candidats` | Candidats inscrits : recherche, filtres, suspension et réactivation |
| `/roles` | Les trois rôles et leurs droits, en lecture seule ; un rôle s'attribue dans `/comptes` |
| `/parametres` | Pays couverts, alertes par e-mail, moyens de paiement, publicités |
| `/journal` | Journal d'audit : recherche, filtres par ressource, administrateur et période |
| `/mon-compte` | Changement de son mot de passe ; seule page ouverte tant qu'il est provisoire |

## Design

Le design suit les maquettes de NBS (27 écrans, livrés en 4 lots). Les couleurs officielles sont `#015E2F`, `#C50011` et
`#FCC104` : ce ne sont pas les codes écrits sur les planches. Couleurs, boutons et tons sont définis une seule fois, dans
`src/styles.css`.

- Polices : Montserrat (titres), Poppins (menus et libellés), Roboto (textes), servies depuis `src/fonts` avec leur licence.
  Icônes : tracés de Tabler (licence MIT, `src/icons`), recopiés dans `shared/icon-paths.ts`. Rien n'est chargé d'un autre site.
- La catégorie d'un avis s'appelle « Domaine » sur toutes ses pages ; « Catégories » désigne la liste à gérer.
- Le menu ne liste que des pages qui existent et que le rôle peut ouvrir (`layout/menu.ts`).
- Les nombres affichés viennent toujours de l'API. Ceux des maquettes sont des exemples.
- La cloche compte les avis en validation et les signalements à traiter.
- L'image du bâtiment, sur la fiche d'un avis, est décorative et la même pour tous.

## Règles

- Le statut `A_VERIFIER` s'affiche « En validation ».
- La corbeille de la liste archive l'avis, après confirmation : un avis ne se supprime jamais.
- Un avis nouveau est enregistré en brouillon au passage à l'étape des pièces jointes, car un PDF se rattache à un avis existant.
- La description reste un texte simple : les boutons de liste insèrent des puces ou des numéros, sans mise en forme.
- L'onglet « Commentaires » reprend les motifs et commentaires laissés lors des changements de statut.
- Les droits et les transitions sont décidés par le backend. Les boutons affichés viennent de `allowedActions`.
- Chaque modification envoie la version relue. Si l'avis a changé entre-temps, l'API refuse et la page propose de recharger.
- Un champ laissé vide est envoyé à `null` : l'interface n'invente et ne préremplit aucune information.
- Le texte d'un avis est affiché tel quel, jamais interprété comme du HTML.
- Les PDF s'ajoutent sur la page d'un avis enregistré, tant qu'il est modifiable. Ils se téléchargent, sans s'ouvrir dans
  l'administration.
- Une source ajoutée depuis la saisie n'est pas autorisée pour la collecte assistée. L'autorisation se donne dans `/sources`.
- Un brouillon déposé par la collecte porte la mention « Collecte » et se filtre par origine. Le nom d'organisme cité par la
  source est affiché à côté du champ, jamais recopié à la place de l'administrateur.
- L'administration ne lance pas la collecte : elle examine ce qu'un programme externe a déposé depuis les sources autorisées.
- `/collecte/import` lit la liste collée dans le navigateur (`collection/offer-list.ts`) et n'enregistre rien avant la validation de
  l'administrateur. Le contenu collé, HTML compris, n'est jamais affiché autrement qu'en texte. La liste reste en mémoire quand on
  ouvre un brouillon, jusqu'à « Vider la liste », la fermeture de l'onglet ou un changement de compte.
- « Fusionner » deux avis en garde un et archive l'autre (ou le rejette s'il est en validation), avec le motif « Doublon de … ».
  Rien n'est recopié de l'un à l'autre. Un avis validé doit d'abord repasser en brouillon.
- Le secteur d'activité d'un organisme est facultatif. Sans lui, ses offres n'apparaissent pas quand un candidat filtre par secteur.
- Un organisme ou une source ne se supprime pas : désactivé, il n'est plus proposé à la saisie, mais les avis existants le
  gardent et les avis publiés restent en ligne.
- Corriger le nom d'un organisme ou d'une source le corrige aussi sur les avis déjà publiés, sans nouvelle validation.
- L'API ne contrôle pas de version pour les organismes et les sources : si deux personnes modifient la même fiche en même
  temps, le dernier enregistrement l'emporte. La désactivation relit la fiche juste avant l'envoi.
- Une traduction ne change ni l'original ni le statut de l'avis. À chaque enregistrement, l'administrateur confirme qu'il l'a
  comparée avec l'original ; sinon elle n'est pas visible du public. Aucun service de traduction automatique n'est utilisé.
- Un paiement en ligne ne se confirme jamais à la main : seul le prestataire le peut. Un dépôt direct se valide sur le relevé de
  l'opérateur, jamais sur la capture seule. Un paiement de développement porte « Simulé ».
- Les annonceurs règlent hors de JobKibar : le montant d'une campagne est « convenu », jamais présenté comme encaissé.
- Les fichiers exportés ne contiennent ni nom, ni adresse e-mail, ni téléphone.
- Les avantages affichés sur `/formules` sont ceux qui existent, les mêmes pour toutes les formules.
- L'aperçu d'une image de campagne et la capture d'un dépôt passent par une adresse `data:` : la politique de sécurité refuse les adresses `blob:`.
- « Traité » et « Rejeté » correspondent à `CORRIGE` et `SANS_SUITE`. Marquer un signalement comme traité ne corrige pas
  l'avis : il faut suspendre celui-ci, le corriger, puis le valider de nouveau.
- Un candidat ne se crée, ne se modifie et ne se supprime pas depuis l'administration. Le motif d'une suspension ne doit
  contenir ni nom ni coordonnées, car le journal le garde.
- Le pays d'un candidat est celui de l'indicatif de son téléphone, pas une adresse déclarée.
- `/parametres` ne rend modifiable que ce qui change réellement la plateforme. Nom, slogan, logo et langue sont en lecture seule.
- Le journal d'audit n'enregistre pas d'adresse IP (décision de NBS). Il montre les rôles actuels de l'auteur, pas ceux du
  moment de l'action.

## Session

Les deux jetons sont gardés dans `localStorage`, pour que la session soit commune aux onglets. En contrepartie, un script
malveillant exécuté dans la page pourrait les lire : ne jamais insérer de HTML non maîtrisé ni de script tiers, et garder
la politique `Content-Security-Policy` stricte appliquée en production. Elle interdit les scripts en ligne : c'est pourquoi
`inlineCritical` est désactivé dans `angular.json`.

Sans « Se souvenir de moi », la session se termine à la fermeture du navigateur : un cookie de session sans contenu
confidentiel, `jobkibar.admin.open`, permet de le savoir. Les jetons, eux, ne passent jamais par un cookie.

Un jeton de renouvellement ne sert qu'une fois. Un verrou commun aux onglets (Web Locks) garantit un seul renouvellement
à la fois. Il n'existe qu'en HTTPS ou sur `localhost`.

## Accès à l'API

Les appels utilisent des adresses relatives (`/api/v1/...`). En développement, `ng serve` les relaie vers le backend
(`proxy.conf.mjs`). En production, le reverse proxy
([Caddyfile](../../infrastructure/production/Caddyfile)) sert l'administration et l'API sur la même origine et renvoie
`index.html` pour toute adresse inconnue hors `/api`. Aucune configuration CORS n'est alors nécessaire.

## Pas encore en place

- Version anglaise de l'interface.
