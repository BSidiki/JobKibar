# jobkibar (application Android)

Consultation des avis de recrutement sans compte : Flutter 3.50, en français et en anglais.

## Démarrage rapide (PowerShell)

Prérequis : Flutter 3.50.4, Android Studio et l'API démarrée. L'installation est décrite dans
[MOBILE_SETUP.md](../docs/development/MOBILE_SETUP.md).

```powershell
flutter pub get
adb reverse tcp:18080 tcp:18080
flutter run --dart-define=JOBKIBAR_API_URL=http://localhost:18080
```

## Commandes

| Commande | Rôle |
|---|---|
| `flutter test` | Tests, sans API ni téléphone |
| `flutter analyze` | Analyse du code |
| `dart format lib test` | Mise en forme du code |
| `flutter build apk --profile --dart-define=JOBKIBAR_API_URL=...` | APK d'essai |

L'organisation du code et les choix sont décrits dans [MOBILE.md](../docs/architecture/MOBILE.md).
