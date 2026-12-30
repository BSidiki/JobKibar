import 'package:flutter_test/flutter_test.dart';
import 'package:jobkibar/app.dart';
import 'package:jobkibar/data/notifications.dart';
import 'package:jobkibar/data/account_controller.dart';
import 'package:jobkibar/l10n/app_localizations_fr.dart';
import 'package:jobkibar/ui/formats.dart';
import 'package:material_ui/material_ui.dart';

import 'fake_api.dart';
import 'screen.dart';

void main() {
  late FakeApi api;
  late MemorySessionStore store;

  setUp(() async {
    api = FakeApi();
    store = MemorySessionStore();
    await AccountController(
      api.client,
      store,
    ).register('awa@exemple.test', 'motdepas', termsVersion: 'essai');
  });

  Future<void> pumpApp(WidgetTester tester, {String language = 'fr'}) async {
    usePhone(tester);
    await tester.pumpWidget(
      JobKibarApp(
        api: api.client,
        sessionStore: store,
        deviceFiles: MemoryDeviceFiles(),
        initialLanguage: language,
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

  /// Une notification de chaque sorte, et une d'une sorte inconnue.
  void addEach() => api.notifications.addAll([
    FakeApi.notification('NOUVELLE_OFFRE', {
      'notice': FakeApi.notice(1),
      'search': {
        'id': 'recherche-1',
        'name': 'Santé',
        'alertEnabled': true,
        'q': 'santé',
        'country': const <String>[],
        'category': const <String>[],
        'type': const <String>[],
      },
    }),
    FakeApi.notification('DATE_LIMITE', {
      'notice': {
        ...FakeApi.notice(2),
        'deadline': DateTime.now()
            .toUtc()
            .add(const Duration(days: 3))
            .toIso8601String()
            .substring(0, 10),
      },
    }),
    FakeApi.notification('DOSSIER_MODIFIE', {'notice': FakeApi.notice(0)}),
    FakeApi.notification('NOUVELLES_OFFRES', {
      'count': 5,
      'organization': {'id': 'org-1', 'name': 'Clinique Exemple'},
    }),
    FakeApi.notification('OFFRE_CORRIGEE', {'notice': FakeApi.notice(0)}),
    FakeApi.notification('PREMIUM_ACTIF', {
      'premiumUntil': '2099-02-15T12:00:00Z',
    }),
    FakeApi.notification('PREMIUM_BIENTOT_FINI', {
      'premiumUntil': '2099-02-15T12:00:00Z',
    }),
    FakeApi.notification('PREMIUM_FINI', {
      'premiumUntil': '2026-12-15T12:00:00Z',
    }),
    FakeApi.notification('DEPOT_REFUSE'),
    FakeApi.notification('ADRESSE_A_VERIFIER'),
    FakeApi.notification('PLUS_TARD'),
  ]);

  testWidgets('la cloche compte les notifications jusqu’à leur ouverture', (
    tester,
  ) async {
    api.notifications.addAll([
      for (var id = 0; id < 3; id++)
        FakeApi.notification('NOUVELLE_OFFRE', {'notice': FakeApi.notice(id)}),
    ]);
    await pumpApp(tester);
    await tap(tester, find.byTooltip('Notifications : 3 nouvelles'));
    expect(find.text('Notifications'), findsOneWidget);
    expect(find.text('Nouvelle offre publiée'), findsNWidgets(3));
    // Vues par le serveur, elles gardent leur point rouge jusqu'à la prochaine ouverture.
    expect(find.byKey(const ValueKey('non-lue')), findsNWidgets(3));
    expect(api.notifications.first['unseen'], isFalse);
    await tap(tester, find.byType(BackButton));
    expect(find.byTooltip('Notifications'), findsOneWidget);
    await tap(tester, find.byTooltip(RegExp('^Notifications')));
    expect(find.byKey(const ValueKey('non-lue')), findsNothing);
  });

  testWidgets('les rappels du suivi mènent à la candidature', (tester) async {
    final application = {
      'noticeId': '1',
      'title': 'Avis numéro 1',
      'organizationName': 'Clinique Exemple',
    };
    String day(int days) => DateTime.now()
        .toUtc()
        .add(Duration(days: days))
        .toIso8601String()
        .substring(0, 10);
    api
      ..premiumUntil = '2099-02-15T12:00:00Z'
      ..notifications.addAll([
        FakeApi.notification('CANDIDATURE_A_ENVOYER', {
          'application': {...application, 'deadline': day(1)},
        }),
        FakeApi.notification('ENTRETIEN_PROCHE', {
          'application': {
            ...application,
            'interviewOn': '2099-01-08',
            'interviewTime': '14:30',
          },
        }),
      ]);
    await pumpApp(tester);
    await tap(tester, find.byTooltip(RegExp('^Notifications')));
    expect(
      find.text('Il reste 1 jour pour « Avis numéro 1 ».'),
      findsOneWidget,
    );
    expect(find.text('Avis numéro 1 : 8 janv. 2099 à 14:30.'), findsOneWidget);
    await tap(tester, find.text('Offres'));
    await tap(tester, find.text('Entretien proche'));
    expect(find.text('Ma candidature'), findsOneWidget);
  });

  testWidgets('chaque sorte se lit, se trie et mène au bon endroit', (
    tester,
  ) async {
    addEach();
    await pumpApp(tester);
    await tap(tester, find.byTooltip(RegExp('^Notifications')));
    expect(find.text('Avis numéro 1 – Clinique Exemple'), findsOneWidget);
    expect(
      find.text('L’offre « Avis numéro 2 » expire dans 3 jours.'),
      findsOneWidget,
    );
    expect(
      find.text('Modification du dossier de candidature : « Avis numéro 0 ».'),
      findsOneWidget,
    );

    await tap(tester, find.text('Mes alertes'));
    expect(find.text('À l’instant'), findsOneWidget);
    await tap(tester, find.text('Offres'));
    expect(find.text('Vérifiez votre adresse e-mail'), findsNothing);
    expect(find.text('Nouvelle offre publiée'), findsOneWidget);
    await tap(tester, find.text('Toutes'));
    // Plus longue que l'écran, la liste se construit en défilant.
    Future<void> open(String text) async {
      await tester.scrollUntilVisible(
        find.text(text),
        150,
        scrollable: find.byType(Scrollable).first,
      );
      await tap(tester, find.text(text));
    }

    await open('Vérifiez votre adresse e-mail');
    expect(find.text('Recevoir un code'), findsOneWidget);
    await tap(tester, find.byType(BackButton));
    await open('Abonnement Premium terminé');
    expect(find.textContaining('pas d’abonnement'), findsOneWidget);
    await tap(tester, find.byType(BackButton));

    await tester.drag(find.byType(Scrollable).first, const Offset(0, 2000));
    await tester.pumpAndSettle();
    await tap(tester, find.text('Offres'));
    await tap(tester, find.text('Rappel : date limite proche'));
    expect(find.text('Détail de l’offre'), findsOneWidget);
    await tap(tester, find.byType(BackButton));
    await tap(tester, find.text('5 nouvelles offres de Clinique Exemple.'));
    expect(api.lastSearch['organizationId'], ['org-1']);
  });

  testWidgets('une rubrique vide le dit ; sans aucune, on explique', (
    tester,
  ) async {
    await pumpApp(tester);
    await tap(tester, find.byTooltip(RegExp('^Notifications')));
    expect(find.text('Aucune notification'), findsOneWidget);
    api.notifications.add(
      FakeApi.notification('NOUVELLE_OFFRE', {'notice': FakeApi.notice(1)}),
    );
    await tap(tester, find.byType(BackButton));
    await tap(tester, find.byTooltip(RegExp('^Notifications')));
    await tap(tester, find.text('Mes alertes'));
    expect(find.text('Rien dans cette rubrique.'), findsOneWidget);
  });

  Future<void> openPreferences(WidgetTester tester) async {
    await tap(tester, find.byTooltip(RegExp('^Notifications')));
    await tap(tester, find.byTooltip('Préférences de notification'));
  }

  testWidgets('les préférences ne changent qu’à l’enregistrement', (
    tester,
  ) async {
    await pumpApp(tester);
    await openPreferences(tester);
    await tap(tester, find.text('Notifications générales'));
    await tap(tester, find.text('Formations et bourses'));
    await tap(tester, find.text('Hebdomadaire'));
    expect(api.notificationSettings['frequency'], 'IMMEDIATE');

    api.forcedStatus = 0;
    await tap(tester, find.text('Enregistrer'));
    expect(find.byType(SnackBar), findsOneWidget);
    expect(find.text('Hebdomadaire'), findsOneWidget);
    api.forcedStatus = null;
    await tap(tester, find.text('Enregistrer'));
    expect(find.text('Préférences enregistrées.'), findsOneWidget);
    expect(api.notificationSettings, {
      'deadlineReminders': false,
      'noticeUpdates': false,
      'mutedTypes': unorderedEquals(['FORMATION', 'BOURSE']),
      'frequency': 'HEBDOMADAIRE',
    });

    await tap(tester, find.byTooltip('Préférences de notification'));
    expect(tester.widget<Switch>(find.byType(Switch).first).value, isFalse);
    expect(tester.widget<Switch>(find.byType(Switch).last).value, isFalse);
  });

  testWidgets('« Immédiate » présente Premium à qui n’est pas abonné', (
    tester,
  ) async {
    await pumpApp(tester);
    await openPreferences(tester);
    AlertFrequency? chosen() => tester
        .widget<RadioGroup<AlertFrequency>>(
          find.byType(RadioGroup<AlertFrequency>),
        )
        .groupValue;
    expect(chosen(), AlertFrequency.daily);
    await tap(tester, find.text('Immédiate'));
    expect(find.textContaining('pas d’abonnement'), findsOneWidget);
    await tap(tester, find.byType(BackButton));
    // Sans choix, la valeur d'origine reste, pour servir à un futur abonné.
    await tap(tester, find.text('Enregistrer'));
    expect(api.notificationSettings['frequency'], 'IMMEDIATE');

    api.premiumUntil = '2099-02-15T12:00:00Z';
    await tap(tester, find.byTooltip('Préférences de notification'));
    expect(chosen(), AlertFrequency.immediate);
  });

  testWidgets('suivre un organisme depuis une fiche, puis depuis la liste', (
    tester,
  ) async {
    await pumpApp(tester);
    await tap(tester, find.text('Avis numéro 0'));
    await tap(tester, find.text('Suivre cet organisme'));
    expect(api.followed, ['org-1']);
    expect(find.text('Organisme suivi'), findsOneWidget);
    await tap(tester, find.byType(BackButton));

    api.followed.add('org-2');
    await tap(tester, find.text('Favoris'));
    // `org-2`, suivi depuis un autre téléphone, n'est connu qu'à l'actualisation.
    await tap(tester, find.byTooltip('Plus d’options'));
    await tap(tester, find.text('Organismes suivis'));
    expect(find.text('Organismes suivis (1)'), findsOneWidget);
    expect(find.text('Clinique Exemple'), findsOneWidget);
    expect(find.text('Entreprise privée'), findsOneWidget);
    expect(find.text('3 offres ouvertes'), findsOneWidget);
    expect(find.text('Aucune offre ouverte'), findsOneWidget);
    await tap(tester, find.byTooltip('Plus d’options'));
    await tap(tester, find.text('Trier par nom'));
    expect(
      tester.getTopLeft(find.text('Banque Exemple')).dy,
      lessThan(tester.getTopLeft(find.text('Clinique Exemple')).dy),
    );
    await tap(tester, find.byTooltip('Retirer des favoris'));
    expect(api.followed, ['org-2']);
    expect(find.text('Organismes suivis (0)'), findsOneWidget);
    await tap(tester, find.text('Clinique Exemple'));
    expect(api.lastSearch['organizationId'], ['org-1']);
  });

  testWidgets('sans organisme suivi, on en choisit un', (tester) async {
    await pumpApp(tester);
    await tap(tester, find.text('Favoris'));
    await tap(tester, find.byTooltip('Plus d’options'));
    await tap(tester, find.text('Organismes suivis'));
    await tap(tester, find.text('Suivre un organisme'));
    await tap(tester, find.textContaining('Clinique Exemple'));
    expect(api.followed, ['org-1']);
    expect(find.text('Organismes suivis (1)'), findsOneWidget);
  });

  testWidgets('les offres favorites se trient et se nettoient', (tester) async {
    api.favorites.addAll(['0', '1', '2']);
    api.expired.add('0');
    api.withdrawn.add('2');
    await pumpApp(tester);
    await tap(tester, find.text('Favoris'));
    expect(find.text('Mes favoris (3)'), findsOneWidget);
    await tap(tester, find.byTooltip('Plus d’options'));
    await tap(tester, find.text('Trier par date limite'));
    expect(
      tester.getTopLeft(find.text('Avis numéro 1')).dy,
      lessThan(tester.getTopLeft(find.text('Avis numéro 0')).dy),
    );
    await tap(tester, find.byTooltip('Plus d’options'));
    await tap(tester, find.text('Retirer les offres expirées'));
    expect(api.favorites, ['1']);
    expect(find.text('Mes favoris (1)'), findsOneWidget);
    await tap(tester, find.byTooltip('Plus d’options'));
    expect(find.text('Retirer les offres expirées'), findsNothing);
  });

  testWidgets('petit écran et grands caractères : rien ne déborde', (
    tester,
  ) async {
    tester.view.physicalSize = const Size(320, 568);
    tester.view.devicePixelRatio = 1;
    tester.platformDispatcher.textScaleFactorTestValue = 2;
    addTearDown(tester.view.reset);
    addTearDown(tester.platformDispatcher.clearTextScaleFactorTestValue);
    addEach();
    api.favorites.add('1');
    api.followed.addAll(['org-1', 'org-2']);
    await pumpApp(tester);
    await tap(tester, find.byTooltip(RegExp('^Notifications')));
    await tester.scrollUntilVisible(
      find.text('Vérifiez votre adresse e-mail'),
      150,
      scrollable: find.byType(Scrollable).first,
    );
    await tap(tester, find.byTooltip('Préférences de notification'));
    await tester.scrollUntilVisible(
      find.text('Hebdomadaire'),
      100,
      scrollable: find.byType(Scrollable).first,
    );
    await tap(tester, find.byType(BackButton));
    await tap(tester, find.byType(BackButton));
    await tap(tester, find.text('Favoris'));
    expect(find.text('Avis numéro 1'), findsOneWidget);
    await tap(tester, find.byTooltip('Plus d’options'));
    await tap(tester, find.text('Organismes suivis'));
    expect(find.text('Clinique Exemple'), findsOneWidget);
  });

  test('le temps écoulé se dit simplement', () {
    final l10n = AppLocalizationsFr();
    final now = DateTime(2026, 12, 29, 10);
    String at(DateTime date) => elapsedLabel(l10n, date, now);
    expect(at(DateTime(2026, 12, 29, 9, 55)), 'Il y a 5 min');
    expect(at(DateTime(2026, 12, 29, 8)), 'Il y a 2 h');
    expect(at(DateTime(2026, 12, 28, 23)), 'Hier');
    expect(at(DateTime(2026, 12, 26, 23)), 'Il y a 3 jours');
    expect(at(now.add(const Duration(minutes: 1))), 'À l’instant');
  });
}
