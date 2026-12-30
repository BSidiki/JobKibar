import 'package:flutter_test/flutter_test.dart';
import 'package:jobkibar/app.dart';
import 'package:jobkibar/data/account_controller.dart';
import 'package:jobkibar/data/personal_files.dart';
import 'package:jobkibar/l10n/app_localizations.dart';
import 'package:jobkibar/ui/shell_page.dart';
import 'package:jobkibar/ui/theme.dart';
import 'package:material_ui/material_ui.dart';

import 'fake_api.dart';
import 'screen.dart';

/// Thème sombre, retour dans l'application, retour en haut de liste et téléphone couché.
void main() {
  late FakeApi api;
  String? savedTheme;

  setUp(() {
    api = FakeApi();
    savedTheme = null;
  });

  Future<void> pumpApp(WidgetTester tester, {String? theme}) async {
    usePhone(tester);
    await tester.pumpWidget(
      JobKibarApp(
        api: api.client,
        sessionStore: MemorySessionStore(),
        deviceFiles: MemoryDeviceFiles(),
        initialTheme: theme,
        onThemeChanged: (name) => savedTheme = name,
        share: (_) async {},
        openLink: (_) async => true,
      ),
    );
    await tester.pumpAndSettle();
  }

  Future<void> tap(WidgetTester tester, Finder target) async {
    await tester.ensureVisible(target);
    await tester.pumpAndSettle();
    await tester.tap(target);
    await tester.pumpAndSettle();
  }

  Brightness brightness(WidgetTester tester) =>
      Theme.of(tester.element(find.byType(Scaffold).last)).brightness;

  Future<void> openSettings(WidgetTester tester) async {
    await tap(tester, find.text('Profil'));
    await tap(tester, find.text('Paramètres'));
  }

  testWidgets('le thème se choisit dans les paramètres et se conserve', (
    tester,
  ) async {
    await pumpApp(tester);
    await openSettings(tester);
    expect(brightness(tester), Brightness.light);
    await tap(tester, find.text('Thème'));
    await tap(tester, find.text('Sombre'));
    expect(savedTheme, 'dark');
    expect(brightness(tester), Brightness.dark);
    expect(find.text('Sombre'), findsOneWidget);

    // Le réglage du téléphone est suivi, même s'il change ensuite.
    tester.platformDispatcher.platformBrightnessTestValue = Brightness.light;
    addTearDown(tester.platformDispatcher.clearPlatformBrightnessTestValue);
    await tap(tester, find.text('Thème'));
    await tap(tester, find.text('Comme le téléphone'));
    expect(savedTheme, 'system');
    expect(brightness(tester), Brightness.light);
    tester.platformDispatcher.platformBrightnessTestValue = Brightness.dark;
    await tester.pumpAndSettle();
    expect(brightness(tester), Brightness.dark);
  });

  testWidgets(
    'le thème enregistré est repris ; un nom inconnu donne le clair',
    (tester) async {
      await pumpApp(tester, theme: 'dark');
      expect(brightness(tester), Brightness.dark);
      await tester.pumpWidget(const SizedBox());
      await pumpApp(tester, theme: 'violet');
      expect(brightness(tester), Brightness.light);
    },
  );

  test('les textes restent lisibles dans les deux thèmes', () {
    double ratio(Color a, Color b) {
      final (la, lb) = (a.computeLuminance(), b.computeLuminance());
      return la > lb ? (la + .05) / (lb + .05) : (lb + .05) / (la + .05);
    }

    for (final jk in [JkPalette.light, JkPalette.dark]) {
      for (final color in [jk.ink, jk.text, jk.muted, jk.primary, jk.red]) {
        for (final background in [jk.surface, jk.raised]) {
          expect(
            ratio(color, background),
            greaterThanOrEqualTo(4.5),
            reason: '$color sur $background',
          );
        }
      }
    }
  });

  testWidgets('hors ligne, le choix du pays explique l’échec', (tester) async {
    api.forcedStatus = 0;
    await pumpApp(tester);
    await openSettings(tester);
    await tap(tester, find.text('Pays / Région'));
    expect(
      find.textContaining('liste des pays n’a pas pu être chargée'),
      findsOneWidget,
    );
    api.forcedStatus = null;
    await tap(tester, find.text('Pays / Région'));
    expect(find.text('Tous les pays'), findsWidgets);
    expect(find.text('Valider'), findsOneWidget);
  });

  testWidgets('au retour, les offres anciennes ou en échec sont rechargées', (
    tester,
  ) async {
    usePhone(tester);
    var now = DateTime(2026, 12, 30, 12);
    final account = AccountController(api.client, MemorySessionStore());
    addTearDown(account.dispose);
    await account.start();
    await tester.pumpWidget(
      MaterialApp(
        theme: jobKibarTheme(),
        locale: const Locale('fr'),
        supportedLocales: AppLocalizations.supportedLocales,
        localizationsDelegates: AppLocalizations.localizationsDelegates,
        home: ShellPage(
          api: api.client,
          account: account,
          openLink: (_) async => true,
          share: (_) async {},
          onToggleLanguage: () {},
          files: PersonalFiles(MemoryDeviceFiles()),
          countries: ValueNotifier(const {}),
          onCountries: (_) {},
          theme: ValueNotifier(ThemeMode.light),
          onTheme: (_) {},
          now: () => now,
        ),
      ),
    );
    await tester.pumpAndSettle();

    Future<int> leaveFor(Duration duration) async {
      final before = api.noticeSearches.length;
      for (final state in [
        AppLifecycleState.inactive,
        AppLifecycleState.hidden,
      ]) {
        tester.binding.handleAppLifecycleStateChanged(state);
      }
      now = now.add(duration);
      for (final state in [
        AppLifecycleState.inactive,
        AppLifecycleState.resumed,
      ]) {
        tester.binding.handleAppLifecycleStateChanged(state);
      }
      await tester.pumpAndSettle();
      return api.noticeSearches.length - before;
    }

    expect(await leaveFor(const Duration(minutes: 5)), 0);
    expect(await leaveFor(const Duration(minutes: 31)), 1);

    api.forcedStatus = 0;
    await leaveFor(const Duration(hours: 1));
    api.forcedStatus = null;
    expect(await leaveFor(const Duration(seconds: 10)), 1);
    expect(find.text('Avis numéro 0'), findsOneWidget);
  });

  testWidgets('toucher l’onglet ouvert ramène en haut', (tester) async {
    tester.view.physicalSize = const Size(400, 600);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.reset);
    api.noticeCount = 20;
    await pumpApp(tester);
    await tester.tap(find.text('Offres').last);
    await tester.pumpAndSettle();
    final position = tester
        .state<ScrollableState>(
          find.descendant(
            of: find.byType(CustomScrollView),
            matching: find.byType(Scrollable),
          ),
        )
        .position;
    position.jumpTo(800);
    await tester.pumpAndSettle();
    await tester.tap(find.text('Offres').last);
    await tester.pumpAndSettle();
    expect(position.pixels, 0);
  });

  for (final theme in ['light', 'dark']) {
    testWidgets('téléphone couché, thème $theme : tout reste visible', (
      tester,
    ) async {
      tester.view.physicalSize = const Size(640, 320);
      tester.view.devicePixelRatio = 1;
      addTearDown(tester.view.reset);
      await pumpApp(tester, theme: theme);
      await tester.tap(find.text('Offres').last);
      await tester.pumpAndSettle();
      await tap(tester, find.text('Avis numéro 0'));
      // Les actions laissent l'essentiel de la hauteur à l'offre.
      final apply = find.widgetWithText(FilledButton, 'Voir l’avis d’origine');
      expect(tester.getTopLeft(apply).dy, greaterThan(200));
      expect(find.text('Partager').hitTestable(), findsOneWidget);
      expect(find.text('Avis numéro 0').hitTestable(), findsOneWidget);
    });
  }
}
