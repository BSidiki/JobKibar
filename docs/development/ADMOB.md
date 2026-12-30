# Publicités Google AdMob

L'application est prête et montre des annonces de test. Ce guide sert à passer aux vraies annonces. Règles vérifiées dans la
documentation de Google le 30 décembre 2026.

## Essayer

Rien à configurer : un APK `debug` ou `profile` affiche les annonces de démonstration de Google, dans les emplacements qu'aucune
campagne de JobKibar n'occupe. On peut les toucher sans risque. Le téléphone doit avoir accès à Internet et aux services Google Play.
Google peut superposer à une annonce de test un petit contrôle de mise en page (« Native Ad Validator ») : il n'existe pas en production.

Ne jamais toucher les vraies annonces de sa propre application : Google peut fermer le compte. Les versions d'essai ignorent donc les
vrais identifiants.

## Passer aux vraies annonces

1. Créer un compte sur <https://admob.google.com>, au nom de la personne ou de la société qui sera payée.
2. Y ajouter l'application Android, puis un bloc d'annonces **Natif**. Dans ses paramètres avancés, choisir le type de média **Image** :
   la vidéo consommerait le forfait Internet des candidats. Noter l'identifiant de l'application (`ca-app-pub-…~…`) et celui du
   bloc (`ca-app-pub-…/…`).
3. Dans **Confidentialité et messages**, publier le message destiné à l'Espace économique européen, au Royaume-Uni et à la Suisse.
4. Dans les contrôles de blocage, écarter les catégories inadaptées à un site d'emploi, par exemple les jeux d'argent.
5. Construire la version de production avec les deux identifiants. S'il en manque un, ou s'il est mal écrit, la construction s'arrête :

   ```powershell
   flutter build appbundle --release `
     --dart-define=JOBKIBAR_API_URL=https://ADRESSE_DE_L_API `
     --dart-define=JOBKIBAR_ADMOB_APP_ID=ca-app-pub-0000000000000000~0000000000 `
     --dart-define=JOBKIBAR_ADMOB_UNIT_ID=ca-app-pub-0000000000000000/0000000000
   ```

6. Une fois l'application publiée sur Google Play, la relier dans AdMob. Google l'examine, en général en 2 à 3 jours ; la diffusion
   est limitée d'ici là.
7. Placer le fichier `app-ads.txt` fourni par AdMob à la racine du site indiqué comme site du développeur sur Google Play.

Ces identifiants ne sont pas des secrets, puisqu'ils se lisent dans l'APK, mais ils ne sont pas versionnés.

## Déclarations Google Play

- **Annonces** : l'application contient des annonces.
- **Identifiant publicitaire** : utilisé, pour la publicité. La bibliothèque de Google ajoute elle-même l'autorisation `AD_ID`.
- **Sécurité des données** : la bibliothèque collecte et partage l'adresse IP (position approximative), les interactions, des
  diagnostics et des identifiants de l'appareil, pour la publicité, l'analyse et la prévention de la fraude. Transmission chiffrée.
- **Politique de confidentialité** : `mobile/assets/legal/` décrit déjà ces échanges ; le texte reste à valider avant la mise en ligne.

## Sources

- [Installation](https://developers.google.com/admob/flutter/quick-start) et
  [consentement](https://developers.google.com/admob/flutter/privacy)
- [Règles des annonces natives](https://support.google.com/admob/answer/6329638)
- [Données à déclarer sur Google Play](https://developers.google.com/admob/android/privacy/play-data-disclosure)
- [Examen de l'application](https://support.google.com/admob/answer/10564477) et
  [app-ads.txt](https://support.google.com/admob/answer/9363762)
- [Pays payés par Western Union](https://support.google.com/admob/answer/1316760), dont le Burkina Faso
