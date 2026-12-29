import 'package:flutter_test/flutter_test.dart';
import 'package:jobkibar/app.dart';
import 'package:jobkibar/data/account_controller.dart';
import 'package:jobkibar/data/campaign.dart';
import 'package:jobkibar/data/models.dart';
import 'package:jobkibar/ui/campaign_card.dart';
import 'package:material_ui/material_ui.dart';

import 'fake_api.dart';
import 'screen.dart';

/// Image de l'annonceur.
final _banner = find.descendant(
  of: find.byType(CampaignCard),
  matching: find.byType(Image),
);

void main() {
  late FakeApi api;
  late MemorySessionStore store;
  late List<Uri> opened;

  setUp(() {
    api = FakeApi();
    store = MemorySessionStore();
    opened = [];
  });

  Future<void> pumpApp(
    WidgetTester tester, {
    String language = 'fr',
    bool linkOpens = true,
    bool list = true,
  }) async {
    usePhone(tester);
    await tester.pumpWidget(
      JobKibarApp(
        api: api.client,
        sessionStore: store,
        deviceFiles: MemoryDeviceFiles(),
        initialLanguage: language,
        share: (_) async {},
        openLink: (uri) async {
          opened.add(uri);
          return linkOpens;
        },
      ),
    );
    await tester.pumpAndSettle();
    if (list) {
      await tester.tap(find.text(language == 'fr' ? 'Offres' : 'Jobs').last);
      await tester.pumpAndSettle();
    }
  }

  Future<void> signIn({required bool premium}) async {
    await AccountController(
      api.client,
      store,
    ).register('awa@exemple.test', 'motdepas', termsVersion: 'essai');
    if (premium) api.premiumUntil = '2099-01-01T00:00:00Z';
  }

  /// Écran assez haut pour montrer une longue liste.
  void useTallScreen(WidgetTester tester, double height) {
    tester.view.physicalSize = Size(400, height);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.reset);
  }

  test(
    'la première suit le 2e avis, les autres tous les 12, sans répétition',
    () {
      final notices = [
        for (var index = 0; index < 40; index++)
          NoticeSummary.fromJson(FakeApi.notice(index)),
      ];
      final campaigns = [
        for (final id in ['a', 'b', 'c'])
          Campaign.fromJson(FakeApi.campaign(id)),
      ];
      List<int> positions(int count) => [
        for (final (index, entry) in withCampaigns(
          notices.take(count).toList(),
          campaigns,
        ).indexed)
          if (entry is CampaignEntry) index,
      ];
      expect(positions(40), [2, 15, 28]);
      expect(positions(15), [2, 15]);
      expect(positions(1), [1]);
      expect(positions(0), isEmpty);
    },
  );

  testWidgets('identifiée comme publicité, elle ouvre le lien et compte', (
    tester,
  ) async {
    useTallScreen(tester, 1600);
    api.campaigns['LISTE'] = [FakeApi.campaign('ad-1', imageId: 'img')];
    await pumpApp(tester);
    expect(
      find.bySemanticsLabel(RegExp('Publicité · École Exemple')),
      findsOneWidget,
    );
    expect(_banner, findsOneWidget);
    expect(api.campaignEvents, ['ad-1/views']);

    await tester.tap(find.text('Formation ad-1'));
    await tester.pumpAndSettle();
    expect(opened, [Uri.parse('https://annonceur.test/')]);
    expect(api.campaignEvents, ['ad-1/views', 'ad-1/clicks']);
  });

  testWidgets('à l’accueil, seule la publicité affichée est comptée', (
    tester,
  ) async {
    useTallScreen(tester, 1600);
    api.campaigns['LISTE'] = [
      FakeApi.campaign('ad-1', imageId: 'img'),
      FakeApi.campaign('ad-2'),
    ];
    await pumpApp(tester, list: false);
    expect(api.campaignEvents, ['ad-1/views']);
    await tester.fling(
      find.text('Formation ad-1'),
      const Offset(-300, 0),
      1000,
    );
    await tester.pumpAndSettle();
    expect(api.campaignEvents, ['ad-1/views', 'ad-2/views']);
  });

  testWidgets('hors de l’écran, elle ne compte qu’une fois visible', (
    tester,
  ) async {
    useTallScreen(tester, 400);
    api
      ..noticeCount = 20
      ..campaigns['LISTE'] = [FakeApi.campaign('ad-1')];
    await pumpApp(tester);
    expect(api.campaignEvents, isEmpty);

    final list = find.byType(Scrollable).first;
    await tester.scrollUntilVisible(
      find.text('Formation ad-1'),
      200,
      scrollable: list,
    );
    await tester.pumpAndSettle();
    await tester.drag(list, const Offset(0, -150));
    await tester.pumpAndSettle();
    expect(api.campaignEvents, ['ad-1/views']);

    // Revenir dessus ne la compte pas de nouveau.
    await tester.drag(list, const Offset(0, -1200));
    await tester.pumpAndSettle();
    await tester.drag(list, const Offset(0, 1200));
    await tester.pumpAndSettle();
    expect(api.campaignEvents, ['ad-1/views']);
  });

  testWidgets('un défilement d’un seul coup la compte aussi', (tester) async {
    useTallScreen(tester, 400);
    api
      ..noticeCount = 20
      ..campaigns['LISTE'] = [FakeApi.campaign('ad-1')];
    await pumpApp(tester);
    final list = tester.state<ScrollableState>(find.byType(Scrollable).first);
    list.position.jumpTo(250);
    await tester.pumpAndSettle();
    expect(find.text('Formation ad-1').hitTestable(), findsOneWidget);
    expect(api.campaignEvents, ['ad-1/views']);
  });

  testWidgets('sans lien, elle ne se touche pas', (tester) async {
    useTallScreen(tester, 1600);
    api.campaigns['LISTE'] = [FakeApi.campaign('ad-1', url: null)];
    await pumpApp(tester);
    await tester.tap(find.text('Formation ad-1'));
    await tester.pumpAndSettle();
    expect(opened, isEmpty);
    expect(api.campaignEvents, ['ad-1/views']);
  });

  testWidgets('un lien qui ne s’ouvre pas n’est pas compté', (tester) async {
    useTallScreen(tester, 1600);
    api.campaigns['LISTE'] = [FakeApi.campaign('ad-1')];
    await pumpApp(tester, linkOpens: false);
    await tester.tap(find.text('Formation ad-1'));
    await tester.pumpAndSettle();
    expect(api.campaignEvents, ['ad-1/views']);
  });

  testWidgets('en anglais, le français remplace un texte absent', (
    tester,
  ) async {
    useTallScreen(tester, 1600);
    api.campaigns['LISTE'] = [FakeApi.campaign('ad-1', english: true)];
    await pumpApp(tester, language: 'en');
    expect(
      find.bySemanticsLabel(RegExp('Advertisement · École Exemple')),
      findsOneWidget,
    );
    expect(find.text('Training ad-1'), findsOneWidget);

    api.campaigns['LISTE'] = [FakeApi.campaign('ad-2')];
    await tester.fling(
      find.byType(CustomScrollView),
      const Offset(0, 400),
      1000,
    );
    await tester.pumpAndSettle();
    expect(find.text('Formation ad-2'), findsOneWidget);
  });

  testWidgets('un abonné Premium n’en voit aucune, dès l’ouverture', (
    tester,
  ) async {
    useTallScreen(tester, 1600);
    await signIn(premium: true);
    api.campaigns['LISTE'] = [FakeApi.campaign('ad-1')];
    api.campaigns['FICHE'] = [FakeApi.campaign('ad-2')];
    await pumpApp(tester);
    expect(find.byType(CampaignCard), findsNothing);
    await tester.tap(find.text('Avis numéro 0'));
    await tester.pumpAndSettle();
    expect(find.text('Texte original <b>brut</b>'), findsOneWidget);
    expect(find.byType(CampaignCard), findsNothing);
    // La sélection sans compte n'est jamais demandée, même avant la reprise de la session.
    expect(
      api.requests.where((uri) => uri.path.endsWith('/public/campaigns')),
      isEmpty,
    );
  });

  testWidgets('un candidat sans Premium les voit', (tester) async {
    useTallScreen(tester, 1600);
    await signIn(premium: false);
    api.campaigns['LISTE'] = [FakeApi.campaign('ad-1')];
    await pumpApp(tester);
    expect(find.text('Formation ad-1'), findsOneWidget);
  });

  testWidgets('les pays choisis sont transmis, et la fiche donne le sien', (
    tester,
  ) async {
    useTallScreen(tester, 1600);
    api.campaigns['FICHE'] = [FakeApi.campaign('ad-2')];
    await pumpApp(tester);
    for (final target in [
      find.byTooltip('Filtres'),
      find.text('Burkina Faso (BF)'),
      find.text('Niger (NE)'),
      find.textContaining('Appliquer'),
    ]) {
      await tester.tap(target);
      await tester.pumpAndSettle();
    }
    Iterable<Uri> asked() =>
        api.requests.where((uri) => uri.path.endsWith('/public/campaigns'));
    expect(asked().first.queryParametersAll['country'], isNull);
    expect(asked().last.queryParametersAll['country'], ['BF', 'NE']);

    await tester.tap(find.text('Avis numéro 0'));
    await tester.pumpAndSettle();
    expect(asked().last.queryParametersAll, {
      'placement': ['FICHE'],
      'country': ['BF'],
    });
    expect(find.text('Formation ad-2'), findsOneWidget);
    expect(api.campaignEvents, ['ad-2/views']);
  });

  testWidgets('image ou service en panne : les avis restent lisibles', (
    tester,
  ) async {
    useTallScreen(tester, 1600);
    api.campaigns['LISTE'] = [FakeApi.campaign('ad-1', imageId: 'broken')];
    await pumpApp(tester);
    expect(find.text('Formation ad-1'), findsOneWidget);
    expect(_banner, findsNothing);

    api.gate = (uri) async {
      api.forcedStatus = uri.path.contains('campaigns') ? 500 : null;
    };
    await tester.fling(
      find.byType(CustomScrollView),
      const Offset(0, 400),
      1000,
    );
    await tester.pumpAndSettle();
    expect(find.byType(CampaignCard), findsNothing);
    expect(find.text('Avis numéro 0'), findsOneWidget);
  });

  testWidgets('petit écran et grands caractères : rien ne déborde', (
    tester,
  ) async {
    useTallScreen(tester, 3000);
    tester.view.physicalSize = const Size(320, 3000);
    tester.platformDispatcher.textScaleFactorTestValue = 2;
    addTearDown(tester.platformDispatcher.clearTextScaleFactorTestValue);
    api.campaigns['LISTE'] = [FakeApi.campaign('ad-1', imageId: 'img')];
    await pumpApp(tester);
    expect(find.text('Formation ad-1'), findsOneWidget);
  });
}
