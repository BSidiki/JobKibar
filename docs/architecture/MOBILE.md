# Architecture de l'application Android

## Organisation

```text
mobile/lib
├── main.dart      Démarrage : adresse de l'API, langue mémorisée, ouverture des liens
├── app.dart       Thème, langue, démarrage et bienvenue
├── config.dart    Contrôle de l'adresse de l'API
├── data/          Modèles, critères de recherche, client HTTP, état de la liste, session et favoris
├── cv/            CV : contenu dans une langue (`cv_sheet.dart`), puis mise en page en PDF (`cv_pdf.dart`)
├── ui/            Onglets (`shell_page.dart`), pages et composants ; `brand/` : logo, pictogrammes, drapeaux, décors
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
| Création du CV en PDF | `pdf` ; polices Noto Sans et Noto Serif réduites aux lettres latines, dont celles des langues nationales |
| Enregistrement d'un PDF | `flutter_file_dialog` : la personne choisit l'emplacement, sans autorisation à demander |
| Session | `flutter_secure_storage` : chiffrée par une clé du téléphone, exclue des sauvegardes Android |
| Identifiant Android | `bf.jobkibar.app` ; il ne pourra plus changer après la première publication sur Google Play |

## Identité visuelle

Les écrans suivent les maquettes remises par NBS en décembre 2026. Les couleurs et les styles de texte sont tous dans
`ui/theme.dart` : Montserrat gras pour les titres, Poppins pour les boutons et les menus, Roboto pour le texte.

- Les couleurs sont celles relevées sur l'image des maquettes. Les codes écrits sur la planche (#0B5D45, #C8102E, #E7B84B)
  donnent des teintes différentes. NBS a retenu les premières le 29 décembre 2026 : #015E2F, #C50011 et #FCC104.
- Le logo est un tracé vectoriel redessiné d'après la planche (`ui/brand/logo.dart`), en attendant le fichier officiel. Les
  illustrations de `assets/images/` viennent des mêmes maquettes. Le bâtiment d'une fiche est une image générale.
- Les pictogrammes viennent de Tabler Icons (MIT). Les licences des polices sont à côté de leurs fichiers.

## Règles

- **Onglets** : Accueil, Offres, Favoris, Profil, sans menu latéral. Le retour d'Android mène à l'accueil avant de quitter.
- **Bienvenue** : montrée une seule fois. La page de démarrage dure moins de deux secondes, pendant que les offres se chargent.
- **Accueil** : « Emplois » réunit CDI et CDD, « Autres » les consultances. Le bandeau Premium mène à la page de l'application,
  et disparaît pour un abonné ou si l'offre est fermée.
- **Bâtiments des listes** : décor choisi d'après l'identifiant de l'organisme (`ui/brand/building.dart`), sans le représenter.
- **Filtres** : le nombre d'offres du bouton vient de l'API, après une courte pause. Sans réponse, le bouton sert encore. Le tri
  et les critères absents de la maquette sont sous « Autres critères ».
- **Notifications** : la cloche de l'accueil ouvre la liste calculée par le serveur, sans rien envoyer au téléphone. Le point rouge de la
  cloche signale celles arrivées depuis la dernière ouverture ; leur nombre est lu par le lecteur d'écran. La roue dentée mène aux
  préférences, qui ne s'enregistrent qu'avec leur bouton. « Mes alertes » ne garde que ce qui vient des recherches enregistrées.

- **Fréquence des alertes** : sans abonnement, « Immédiate » présente Premium et le serveur envoie chaque jour.
- **Pays** : ceux des paramètres, tous par défaut, filtrent l'accueil et les offres ; les filtres les changent pour une recherche.
  La liste vient de l'API.
- **Photo et CV** : gardés dans le dossier privé de l'application (`data/personal_files.dart`), séparés par compte, jamais envoyés
  au serveur ni sauvegardés par Android. Ils s'effacent avec le compte. Le CV ne sort du téléphone que par « Partager ».
- **CV saisi dans l'application** (`data/cv.dart`, `ui/cv_page.dart`) : sept étapes, écrites sur le téléphone à chaque frappe, avec les
  mêmes règles que la photo et le CV en PDF. Chaque texte existe en français et en anglais ; un texte non traduit reste dans l'autre
  langue, et l'aperçu le dit. Rien n'est traduit automatiquement.
- **Modèles de CV** : « Simple » en français est gratuit. « Moderne », « Élégant », « Bandeau » et l'anglais se regardent librement, avec
  « Aperçu » en travers, et ne s'enregistrent ou ne se partagent qu'avec Premium, d'après la réponse du serveur. Le PDF est fait sur le
  téléphone : cette limite n'a pas la force d'un contrôle du serveur.
- **Ajouter un modèle** : une valeur de `CvTemplate` et une classe `_Layout`. Rendre des éléments à plat, chacun plus petit qu'une page, sinon
  un long CV ne peut pas se couper.
- **Thème** : clair, comme les maquettes, tant que la personne ne choisit pas « Sombre » ou « Comme le téléphone » dans les
  paramètres. Une page prend ses couleurs dans `context.jk` (`JkPalette`, une palette par thème) ; `JobKibarColors` ne sert qu'aux
  couleurs d'identité, identiques partout. Les cartes dorées et leurs textes gardent leurs couleurs claires (`LightSurface`).
- **Retour dans l'application** : après trente minutes d'absence, les offres sont rechargées ; une liste en échec l'est toujours.
  Toucher l'onglet déjà ouvert ramène en haut de la page.
- **Téléphone couché** : sous 480 points de haut (`isShortScreen`), les barres du bas tiennent sur une ligne.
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
- **Compte** : jamais demandé pour consulter. Il n'est proposé qu'après la présentation, en touchant un favori ou dans les onglets
  personnels, et l'avis choisi est ajouté dès l'inscription. Le nom sert à saluer ; le téléphone, facultatif,
  permet de se connecter. Le mot de passe n'est jamais conservé sur le téléphone.
- **Présentation** : trois pages à la première ouverture, puis la connexion, où « Continuer sans compte » mène à l'accueil.
- **Se souvenir de moi** : sans cette case, la session n'est pas écrite sur le téléphone et s'arrête avec l'application.
- **Conditions et confidentialité** : textes dans `assets/legal/`, affichés comme provisoires tant que leur éditeur ne les a pas
  validés. Changer `legalVersion` (`lib/ui/legal_page.dart`) à chaque modification : le serveur garde la version acceptée.
- **Codes par e-mail** : la vérification de l'adresse est proposée dans « Profil », jamais imposée. Un mot de passe oublié
  se remplace depuis la page de connexion, et reconnecte aussitôt.
- **Session** : `AccountController` ajoute et renouvelle les jetons, un renouvellement à la fois. L'absence de réseau ne
  déconnecte pas ; seul un refus du serveur le fait.
- **Favoris** : le cœur change aussitôt, et revient à son état si le serveur refuse. Un avis expiré ou retiré reste
  dans la liste avec son explication.
- **Organismes** : le cœur d'un organisme, dans « Mes favoris » ou sur la fiche d'un avis, le suit. Ses nouvelles offres arrivent
  dans les notifications, pas par e-mail.
- **Recherches enregistrées** : « Créer une alerte » apparaît dès qu'un critère est choisi. Les dates ne sont pas gardées,
  et la page le dit : figées, elles videraient la recherche avec le temps. Toucher une recherche la relance.
- **Alertes** : par e-mail, dans la langue de l'application lors du dernier réglage. Tant que l'adresse n'est pas vérifiée,
  « Mes alertes » explique qu'elles attendent et propose de la vérifier.
- **Candidatures** : suivi personnel réservé à Premium, depuis une offre ou le profil. JobKibar n'envoie rien et n'apprend aucune
  réponse : la personne note elle-même chaque étape, l'heure et le lieu de l'entretien, et les réponses reçues. Une convocation, une
  acceptation ou un refus fait avancer l'étape. La liste met en premier l'échéance la plus proche. Après l'abonnement, la personne peut
  encore lire et effacer son suivi.
- **Dossier envoyé** : jusqu'à dix PDF par candidature (CV créé dans l'application, CV importé ou autre fichier), gardés sur le
  téléphone seulement, avec les mêmes règles que la photo et le CV. Ils ne suivent pas la personne sur un autre téléphone.
- **Lettres de motivation** (`ui/letter_pages.dart`) : depuis une offre, avec Premium, si le serveur les propose. Un accord est demandé
  avant le premier envoi et se retire sur la même page. `cvForLetter` n'envoie que le métier, le profil, les expériences, les
  formations, les compétences et les langues ; il en retire le nom, les adresses, les liens et les numéros, et la personne peut lire ce qui
  part. La lettre se corrige, se copie et s'imprime en PDF ; le téléphone y ajoute l'en-tête et la signature. Elle reste sur ce
  téléphone, une par offre, et se relit après l'abonnement.
- **Amélioration du CV** (`ui/cv_review_page.dart`, `data/cv_review.dart`) : depuis « Mon CV », dans la langue choisie, avec le même
  accord que les lettres. Chaque proposition s'accepte, s'ignore ou s'annule ; rien d'autre ne modifie le CV. Le nom et les coordonnées
  partent sous forme de repères (`⟦1⟧`) remis à leur place au retour : une proposition qui en perd un est écartée. Une proposition ne
  vaut plus si le texte du CV a changé entre-temps. Informations personnelles, centres d'intérêt et références ne partent jamais.
- **Entretiens simulés** (`ui/interview_practice_page.dart`, `data/interview_practice.dart`) : depuis « Préparer un entretien », avec le
  même accord. Une question à la fois ; la personne répond à voix haute puis écrit ou dicte avec son clavier, sans micro dans
  l'application. L'entretien en cours, un seul, reste sur le téléphone et se reprend. Chaque commentaire garde la réponse qu'il juge.
- **Fiches d'entretien** (`ui/interview_pages.dart`) : écrites d'avance et servies par l'API, sans IA. La fiche générale est ouverte à
  tout compte, celles des métiers à Premium. La réponse d'exemple reste cachée tant que la question n'est pas touchée. Les fiches déjà
  reçues se lisent hors ligne.
- **Premium** : l'application montre l'état de l'abonnement, donné par le serveur, et dit qu'il se prend sur le site. Par défaut,
  ni prix, ni paiement, ni lien : Google Play interdit de mener à un autre moyen de paiement, et ses exceptions ne couvrent pas nos
  trois pays ([règles](https://support.google.com/googleplay/android-developer/answer/9858738), lues le 30/12/2026).
  N'annoncer que des avantages qui existent.
- **Achat dans l'application** : seulement dans un APK construit avec `JOBKIBAR_PURCHASE=true`, distribué hors de Google Play.
  Opérateur, formule, code USSD à copier (ou numéro, pour Wave), preuve, puis suivi de la demande, relue toutes les 20 secondes.
  L'application ne lance pas le code elle-même. La capture part en JPEG réduit, sans la position ni l'appareil enregistrés dans
  la photo. Sans numéro de dépôt ouvert, un bouton mène à la page web `/premium/`.
- **Publicité** : fond doré et étiquette « Pub », lue « Publicité », avec le nom de l'annonceur, pour ne jamais passer pour un avis. Dans la
  liste, après le 2e avis puis tous les 12 ; sur une fiche, une seule, en bas. L'accueil montre celles de la liste, sous la
  2e offre récente et sans défilement automatique. Jamais sur une liste vide, jamais deux fois la même.
  Aucune pour un abonné Premium. Un échec est silencieux : il manque une publicité, jamais un avis.
- **Comptage publicitaire** : un affichage compte quand la moitié de la publicité est visible, une fois par chargement de la
  liste ; un clic, quand le lien s'est ouvert.
- **Google AdMob** (`admob.dart`, `data/network_ads.dart`) : les campagnes de JobKibar passent d'abord ; les annonces de Google prennent
  les places restantes, avec la même étiquette « Pub ». Il faut au moins deux offres. La place est réservée pendant le chargement et
  disparaît sans annonce : rien ne doit bouger sous le doigt. Annonces classées « PG » au plus, son coupé.
- **Consigne du serveur** : `networkAds` à `false`, dans la réponse des campagnes, retire les annonces de Google. Champ absent :
  elles restent permises. Sans réponse, la dernière consigne reçue vaut toujours.
- **AdMob et Premium** : la régie ne démarre, ni ne reçoit de donnée, qu'une fois établi que la personne n'est pas abonnée. Si le serveur
  ne répond pas, un compte connecté ne voit aucune annonce.
- **Consentement** : demandé par l'outil de Google (UMP) à chaque ouverture, avant toute annonce, dans les pays couverts par les messages
  publiés dans le compte AdMob. « Choix publicitaires » apparaît alors dans les paramètres.
- **Identifiants AdMob** : une version `debug` ou `profile` n'affiche que les annonces de démonstration de Google, une version `release`
  jamais. Sans identifiants, elle n'a pas d'annonce de Google. Voir [ADMOB.md](../development/ADMOB.md).
- **Réseau** : une version de production exige une adresse HTTPS. HTTP n'est accepté que dans les versions `debug` et
  `profile`.

## Restes

Compte AdMob et déclarations Google Play ([ADMOB.md](../development/ADMOB.md)), et notifications sur le téléphone.
Avant Google Play : clé de publication, conservée hors de Git ; page web de demande de suppression de compte et politique de
confidentialité, exigées pour toute application qui crée des comptes.
