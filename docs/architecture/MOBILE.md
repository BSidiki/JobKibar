# Architecture de l'application Android

## Organisation

```text
mobile/lib
├── main.dart      Démarrage : adresse de l'API, langue mémorisée, ouverture des liens
├── app.dart       Thème, langue et page d'accueil
├── config.dart    Contrôle de l'adresse de l'API
├── data/          Modèles, critères de recherche, client HTTP, état de la liste, session et favoris
├── ui/            Pages et composants
└── l10n/          Textes français (référence) et anglais, au format ARB
```

`data/` ne dépend d'aucun écran. Les pages reçoivent le client API en paramètre : les tests le remplacent par une API
simulée (`mobile/test/fake_api.dart`).

## Choix

| Sujet | Choix |
|---|---|
| État | `ChangeNotifier` de Flutter, sans bibliothèque supplémentaire |
| Composants | `material_ui`, qui remplace `package:flutter/material.dart`, déprécié depuis Flutter 3.50 |
| Versions | Dépendances directes fixées dans `pubspec.yaml`, les autres dans `pubspec.lock` |
| Lecture des PDF | `pdfrx` (moteur PDFium), dans l'application : aucun lecteur n'est exigé sur le téléphone |
| Session | `flutter_secure_storage` : chiffrée par une clé du téléphone, exclue des sauvegardes Android |
| Identifiant Android | `bf.jobkibar.app` ; il ne pourra plus changer après la première publication sur Google Play |

## Règles

- **Pays** : les trois sont choisis à chaque ouverture. Le dernier pays choisi ne peut pas être retiré. La liste vient de
  l'API.
- **Langue** : français au premier lancement, quelle que soit la langue du téléphone, puis le dernier choix.
- **Informations absentes** : une donnée que la source ne communique pas n'est pas affichée. Seule l'absence de date
  limite est dite explicitement.
- **Texte de l'avis** : affiché tel quel, avec sa langue d'origine, sans interpréter de balise.
- **Traduction** : affichée d'abord si elle est dans la langue de l'application et que l'original ne l'est pas. Elle est
  toujours annoncée comme telle, et un bouton mène au texte d'origine.
- **Date limite** : le jour même est inclus, en UTC, comme sur le serveur. Elle est mise en évidence les sept derniers jours.
- **Liens** : ouverts dans le navigateur du téléphone, en `http` ou `https` seulement.
- **Erreurs** : l'application traduit elle-même les échecs ; elle n'affiche pas les messages du serveur, rédigés en français.
- **PDF** : lu en mémoire, avec sa taille annoncée avant l'ouverture. Rien n'est enregistré sans « Télécharger », qui passe
  par le navigateur du téléphone et ne demande donc aucune autorisation. Quitter la page interrompt la lecture.
- **Signalement** : anonyme, depuis la fiche d'un avis. Un échec garde la saisie à l'écran.
- **Compte** : jamais demandé pour consulter. Il n'est proposé qu'en touchant un favori, « Mes recherches » ou « Mon compte », et l'avis choisi est
  ajouté dès l'inscription. Le mot de passe n'est jamais conservé sur le téléphone.
- **Codes par e-mail** : la vérification de l'adresse est proposée dans « Mon compte », jamais imposée. Un mot de passe oublié
  se remplace depuis la page de connexion, et reconnecte aussitôt.
- **Session** : `AccountController` ajoute et renouvelle les jetons, un renouvellement à la fois. L'absence de réseau ne
  déconnecte pas ; seul un refus du serveur le fait.
- **Favoris** : le marque-page change aussitôt, et revient à son état si le serveur refuse. Un avis expiré ou retiré reste
  dans la liste avec son explication.
- **Recherches enregistrées** : « Enregistrer la recherche » apparaît dès qu'un critère est choisi. Les dates ne sont pas gardées,
  et la page le dit : figées, elles videraient la recherche avec le temps. Toucher une recherche la relance.
- **Alertes** : par e-mail, dans la langue de l'application lors du dernier réglage. Tant que l'adresse n'est pas vérifiée,
  « Mes recherches » explique qu'elles attendent et propose de la vérifier.
- **Premium** : l'application montre l'état de l'abonnement, donné par le serveur, et dit qu'il se prend sur le site. Ne jamais y
  mettre de prix, de bouton ni de lien d'achat : Google Play impose alors sa propre facturation.
- **Publicité** : couleur propre et mention « Publicité » avec le nom de l'annonceur, pour ne jamais passer pour un avis. Dans la
  liste, après le 4e avis puis tous les 12 ; sur une fiche, une seule, en bas. Jamais sur une liste vide, jamais deux fois la même.
  Aucune pour un abonné Premium. Un échec est silencieux : il manque une publicité, jamais un avis.
- **Comptage publicitaire** : un affichage compte quand la moitié de la publicité est visible, une fois par chargement de la
  liste ; un clic, quand le lien s'est ouvert.
- **Réseau** : une version de production exige une adresse HTTPS. HTTP n'est accepté que dans les versions `debug` et
  `profile`.

## Restes

Publicités Google AdMob, à masquer elles aussi pour les abonnés Premium, et notifications sur le téléphone.
Avant Google Play : clé de publication, conservée hors de Git ; page web de demande de suppression de compte et politique de
confidentialité, exigées pour toute application qui crée des comptes.
