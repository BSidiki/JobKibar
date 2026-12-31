# Application Android sous Windows

Les commandes sont en PowerShell. L'API doit déjà fonctionner sur le PC : voir [LOCAL_SETUP.md](LOCAL_SETUP.md). Les
exemples utilisent le port 18080 ; le remplacer par la valeur de `JOBKIBAR_SERVER_PORT` dans `.env`.

## 1. Installer les outils

1. Installer [Android Studio](https://developer.android.com/studio), l'ouvrir une fois et accepter l'installation proposée.
2. Dans **More Actions > SDK Manager > SDK Tools**, cocher **Android SDK Command-line Tools**, puis **Apply**.
3. Installer Flutter 3.50.4 dans un dossier sans espace ni accent :

   ```powershell
   git clone --branch 3.50.4 --depth 1 https://github.com/flutter/flutter.git D:\outils\flutter
   ```

4. Ajouter au `Path` de l'utilisateur, dans **Modifier les variables d'environnement pour votre compte** :
   `D:\outils\flutter\bin` et `%LOCALAPPDATA%\Android\Sdk\platform-tools`. Rouvrir PowerShell.
5. Accepter les licences, puis vérifier :

   ```powershell
   flutter doctor --android-licenses
   flutter doctor
   ```

   Les lignes **Flutter** et **Android toolchain** doivent être cochées. Visual Studio n'est pas nécessaire.

## 2. Préparer un téléphone ou un émulateur

**Téléphone :** dans **Paramètres > À propos du téléphone**, toucher sept fois **Numéro de build**. Activer ensuite
**Débogage USB** dans les options pour les développeurs, brancher le téléphone et accepter la demande affichée.

**Émulateur :** dans Android Studio, **More Actions > Virtual Device Manager**, créer un appareil et le démarrer.

Dans les deux cas, `flutter devices` doit afficher l'appareil.

## 3. Lancer l'application

```powershell
Set-Location D:\Application\JobKibar\mobile
flutter pub get
adb reverse tcp:18080 tcp:18080
flutter run --dart-define=JOBKIBAR_API_URL=http://localhost:18080
```

`adb reverse` fait passer les demandes du téléphone par le câble USB jusqu'à l'API du PC : il n'y a ni adresse IP à
chercher, ni pare-feu à ouvrir. **À refaire après chaque débranchement** ou redémarrage de l'émulateur.

Seuls les avis au statut `PUBLIE`, dont la date limite n'est pas dépassée, apparaissent.

## 4. Essayer par le Wi-Fi, sans câble

Le téléphone et le PC doivent être sur le même réseau. L'API écoute déjà sur toutes les adresses du PC ; seul le
pare-feu de Windows peut bloquer le téléphone.

1. Trouver l'adresse du PC, par exemple `192.168.1.20` :

   ```powershell
   (Get-NetIPConfiguration | Where-Object IPv4DefaultGateway).IPv4Address.IPAddress
   ```

2. Une seule fois, dans un PowerShell ouvert **en tant qu'administrateur**, autoriser le port pour le réseau local :

   ```powershell
   New-NetFirewallRule -DisplayName "JobKibar API (essai local)" -Direction Inbound -Protocol TCP -LocalPort 18080 -RemoteAddress LocalSubnet -Action Allow
   ```

3. API démarrée, ouvrir `http://192.168.1.20:18080/api/v1/health` dans le navigateur du téléphone. La réponse doit être
   `{"status":"UP"}`. Sinon, l'application ne fonctionnera pas non plus : voir le dépannage.
4. Construire l'APK avec cette adresse :

   ```powershell
   Set-Location D:\Application\JobKibar\mobile
   flutter pub get
   flutter build apk --profile --dart-define=JOBKIBAR_API_URL=http://192.168.1.20:18080
   ```

5. Copier `build\app\outputs\flutter-apk\app-profile.apk` sur le téléphone, l'ouvrir et accepter l'installation.

Si l'adresse du PC change, inutile de reconstruire l'APK : dans l'application, ouvrir « Profil », puis « Serveur d'essai », et saisir
la nouvelle (`10.0.0.5` suffit pour `http://10.0.0.5:18080`). Elle n'est retenue que si l'API y répond. Un nouvel APK construit avec une
autre adresse remplace ce choix. Une version `release` n'a pas ce réglage et refuse HTTP.

Fermer l'accès après les essais, en administrateur :
`Remove-NetFirewallRule -DisplayName "JobKibar API (essai local)"`.

## 5. Construire un APK

APK d'essai, relié à l'API du PC par le câble :

```powershell
flutter build apk --profile --dart-define=JOBKIBAR_API_URL=http://localhost:18080
adb install -r build\app\outputs\flutter-apk\app-profile.apk
```

Pour vendre Premium dans l'application, ajouter `--dart-define=JOBKIBAR_PURCHASE=true` à la commande. Ne jamais l'employer pour la
version envoyée à Google Play, qui interdit ce paiement.

APK relié à l'API en ligne, quand elle existera. L'adresse doit être en HTTPS :

```powershell
flutter build apk --release --dart-define=JOBKIBAR_API_URL=https://ADRESSE_DE_L_API
```

Le fichier est `build\app\outputs\flutter-apk\app-release.apk`. Il est signé avec une clé de test : il s'installe à la
main, mais Google Play le refuse.

Toujours ouvrir cette version sur un téléphone avant de la distribuer : seule la version `release` retire le code jugé inutile, et
les tests ne le voient pas. Si elle s'arrête à l'ouverture, compléter `android/app/proguard-rules.pro`.

## 6. Tests

Sans téléphone ni API :

```powershell
flutter analyze
flutter test
```

## 7. Dépannage

| Symptôme | Solution |
|---|---|
| « Adresse de l'API absente ou invalide » | Relancer avec `--dart-define=JOBKIBAR_API_URL=...` ; en version `release`, l'adresse doit être en HTTPS |
| « Impossible de joindre JobKibar » | Vérifier que l'API répond (`Invoke-RestMethod http://localhost:18080/api/v1/health`), puis refaire `adb reverse` |
| L'API ne répond pas au téléphone par le Wi-Fi | Vérifier l'adresse du PC et la règle du pare-feu. Une règle qui bloque Java est prioritaire : la désactiver dans **Pare-feu Windows Defender > Règles de trafic entrant**. Certains Wi-Fi, surtout invités, isolent les appareils : utiliser `adb reverse` |
| `adb` n'est pas reconnu | Vérifier `%LOCALAPPDATA%\Android\Sdk\platform-tools` dans le `Path`, puis rouvrir PowerShell |
| `more than one device/emulator` | Débrancher un appareil, ou préciser `adb -s IDENTIFIANT reverse ...` (`adb devices`) |
| `this and base files have different roots` | Le projet et le cache de Flutter sont sur deux disques : `$env:PUB_CACHE = "D:\outils\pub-cache"`, `flutter clean`, puis relancer |
| `Because jobkibar requires Flutter SDK version` | Installer la version 3.50.4 indiquée plus haut |
| `INSTALL_FAILED_UPDATE_INCOMPATIBLE` | L'application installée vient d'un autre PC : `adb uninstall bf.jobkibar.app`, puis réinstaller |
| Échec de Gradle avec `429 Too Many Requests` | Le dépôt Maven limite les téléchargements : attendre une minute, puis relancer |
| Liste vide | Publier au moins un avis dans l'administration web |
