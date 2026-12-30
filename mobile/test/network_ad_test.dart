import 'dart:async';

import 'package:flutter_test/flutter_test.dart';
import 'package:jobkibar/admob.dart';
import 'package:jobkibar/app.dart';
import 'package:jobkibar/data/account_controller.dart';
import 'package:jobkibar/data/campaign.dart';
import 'package:jobkibar/data/models.dart';
import 'package:jobkibar/data/network_ads.dart';
import 'package:jobkibar/ui/campaign_card.dart';
import 'package:jobkibar/ui/network_ad_card.dart';
import 'package:material_ui/material_ui.dart';

import 'fake_api.dart';

class _FakeAd implements NetworkAd {
  _FakeAd(this.text);

  final String text;
  bool disposed = false;

  @override
  Widget get view => Text(text);

  @override
  void dispose() => disposed = true;
}

/// Régie simulée : la vraie n'existe que sur un téléphone.
class _FakeNetwork implements AdNetwork {
  bool ready = true;
  bool empty = false;
  bool options = false;
  int prepared = 0;
  int privacyShown = 0;

  /// Réponse retenue tant que ce jalon n'est pas franchi.
  Completer<void>? gate;
  final List<_FakeAd> ads = [];
  final List<String> badges = [];

  @override
  Future<bool> prepare() async {
    prepared++;
    return ready;
  }

  @override
  Future<bool> privacyOptionsRequired() async => options;

  @override
  Future<void> showPrivacyOptions() async => privacyShown++;

  @override
  Future<NetworkAd?> load({
    required String badge,
    required String label,
  }) async {
    badges.add('$badge/$label');
    await gate?.future;
    if (empty) return null;
    final ad = _FakeAd('Annonce ${ads.length}');
    ads.add(ad);
    return ad;
  }
}

void main() {
  late FakeApi api;
  late MemorySessionStore store;
  late _FakeNetwork network;

  setUp(() {
    api = FakeApi();
    store = MemorySessionStore();
    network = _FakeNetwork();
  });

  Future<void> pumpApp(
    WidgetTester tester, {
    double height = 1800,
    double width = 400,
    Duration splash = Duration.zero,
  }) async {
    tester.view.physicalSize = Size(width, height);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.reset);
    await tester.pumpWidget(
      JobKibarApp(
        api: api.client,
        sessionStore: store,
        deviceFiles: MemoryDeviceFiles(),
        share: (_) async {},
        openLink: (_) async => true,
        adNetwork: network,
        splashDuration: splash,
      ),
    );
    if (splash == Duration.zero) await tester.pumpAndSettle();
  }

  Future<void> openList(WidgetTester tester) async {
    await tester.tap(find.text('Offres').last);
    await tester.pumpAndSettle();
  }

  Future<void> pullToRefresh(WidgetTester tester) async {
    await tester.fling(
      find.byType(CustomScrollView),
      const Offset(0, 400),
      1000,
    );
    await tester.pumpAndSettle();
  }

  Future<void> signIn({required bool premium}) async {
    await AccountController(
      api.client,
      store,
    ).register('awa@exemple.test', 'motdepas', termsVersion: 'essai');
    if (premium) api.premiumUntil = '2099-01-01T00:00:00Z';
  }

  test('les campagnes passent d’abord, la régie prend les places libres', () {
    final notices = [
      for (var index = 0; index < 40; index++)
        NoticeSummary.fromJson(FakeApi.notice(index)),
    ];
    final campaigns = [Campaign.fromJson(FakeApi.campaign('a'))];
    List<String> ads(
      int count,
      List<Campaign> campaigns, {
      Set<int> refused = const {},
    }) => [
      for (final (index, entry) in withAds(
        notices.take(count).toList(),
        campaigns,
        networkOpen: (slot) => !refused.contains(slot),
      ).indexed)
        if (entry is CampaignEntry)
          'campagne $index'
        else if (entry is NetworkAdEntry)
          'régie $index',
    ];
    expect(ads(40, campaigns), [
      'campagne 2',
      'régie 15',
      'régie 28',
      'régie 41',
    ]);
    expect(ads(40, campaigns, refused: {2}), [
      'campagne 2',
      'régie 15',
      'régie 40',
    ]);
    expect(ads(40, []), hasLength(4));
    // Jamais plus d'annonces que d'offres.
    expect(ads(1, []), isEmpty);
    expect(ads(0, []), isEmpty);
  });

  test('annonces de test en essai, vrais identifiants en production', () {
    const appId = 'ca-app-pub-1234567890123456~1234567890';
    const unitId = 'ca-app-pub-1234567890123456/1234567890';
    String? unit(bool release, String appId, String unitId) =>
        adUnitFor(release: release, appId: appId, unitId: unitId);
    expect(unit(false, '', ''), demoUnitId);
    expect(unit(false, appId, unitId), demoUnitId);
    expect(unit(true, appId, unitId), unitId);
    expect(unit(true, '', ''), isNull);
    expect(unit(true, '', unitId), isNull);
    expect(unit(true, appId, appId), isNull);
    expect(unit(true, appId, demoUnitId), isNull);
  });

  testWidgets('sans campagne, une annonce occupe chaque emplacement', (
    tester,
  ) async {
    await pumpApp(tester);
    expect(find.text('Annonce 0'), findsOneWidget);
    expect(network.badges, ['Pub/Publicité']);

    await openList(tester);
    expect(find.text('Annonce 1'), findsOneWidget);
    await tester.tap(find.text('Avis numéro 0'));
    await tester.pumpAndSettle();
    expect(find.text('Annonce 2'), findsOneWidget);
    expect(network.prepared, 1);

    // Quitter la fiche libère son annonce, pas celles des onglets.
    await tester.tap(find.byType(BackButton).last);
    await tester.pumpAndSettle();
    expect(network.ads.map((ad) => ad.disposed), [false, false, true]);
  });

  testWidgets('une campagne de JobKibar garde sa place', (tester) async {
    api.campaigns['LISTE'] = [FakeApi.campaign('ad-1')];
    api.campaigns['FICHE'] = [FakeApi.campaign('ad-2')];
    await pumpApp(tester);
    await openList(tester);
    await tester.tap(find.text('Avis numéro 0'));
    await tester.pumpAndSettle();
    expect(find.byType(CampaignCard), findsOneWidget);
    expect(find.byType(NetworkAdCard), findsNothing);
    expect(network.badges, isEmpty);
  });

  testWidgets('le serveur peut fermer les places à la régie', (tester) async {
    api
      ..networkAds = false
      ..campaigns['LISTE'] = [FakeApi.campaign('ad-1')];
    await pumpApp(tester);
    expect(find.text('Avis numéro 0'), findsOneWidget);
    expect(network.badges, isEmpty);
    await openList(tester);
    expect(find.byType(CampaignCard), findsOneWidget);

    // Sans réponse, la dernière consigne connue vaut toujours.
    api.gate = (uri) async {
      api.forcedStatus = uri.path.endsWith('/campaigns') ? 500 : null;
    };
    await pullToRefresh(tester);
    expect(find.byType(CampaignCard), findsNothing);
    expect(find.byType(NetworkAdCard), findsNothing);
    expect(network.badges, isEmpty);

    api
      ..gate = null
      ..forcedStatus = null
      ..networkAds = true
      ..campaigns.clear();
    await pullToRefresh(tester);
    expect(find.byType(NetworkAdCard), findsOneWidget);
  });

  testWidgets('rien n’est demandé avant la réponse sur les campagnes', (
    tester,
  ) async {
    final answered = Completer<void>();
    api.gate = (uri) async {
      if (uri.path.contains('campaigns')) await answered.future;
    };
    await pumpApp(tester);
    expect(find.text('Avis numéro 0'), findsOneWidget);
    expect(network.badges, isEmpty);
    answered.complete();
    await tester.pumpAndSettle();
    expect(find.text('Annonce 0'), findsOneWidget);
  });

  testWidgets('pour un abonné Premium, la régie n’est jamais démarrée', (
    tester,
  ) async {
    await signIn(premium: true);
    await pumpApp(tester);
    await openList(tester);
    await tester.tap(find.text('Avis numéro 0'));
    await tester.pumpAndSettle();
    expect(find.byType(NetworkAdCard), findsNothing);
    expect(network.prepared, 0);
    expect(network.badges, isEmpty);
  });

  testWidgets('abonnement inconnu : aucune annonce', (tester) async {
    await signIn(premium: true);
    api.gate = (uri) async {
      api.forcedStatus = uri.path.endsWith('/candidate/premium') ? 500 : null;
    };
    await pumpApp(tester);
    expect(find.text('Avis numéro 0'), findsOneWidget);
    expect(network.prepared, 0);
  });

  testWidgets('un candidat sans Premium les voit, jusqu’à son abonnement', (
    tester,
  ) async {
    await signIn(premium: false);
    await pumpApp(tester);
    await openList(tester);
    expect(find.text('Annonce 1'), findsOneWidget);

    api.premiumUntil = '2099-01-01T00:00:00Z';
    await pullToRefresh(tester);
    expect(find.byType(NetworkAdCard), findsNothing);
    expect(network.ads.every((ad) => ad.disposed), isTrue);
  });

  testWidgets('sans annonce disponible, la place disparaît puis est retentée', (
    tester,
  ) async {
    network.empty = true;
    await pumpApp(tester);
    await openList(tester);
    expect(find.byType(NetworkAdCard), findsNothing);
    expect(find.text('Avis numéro 2'), findsOneWidget);

    network.empty = false;
    await pullToRefresh(tester);
    expect(find.byType(NetworkAdCard), findsOneWidget);
    expect(find.textContaining('Annonce'), findsOneWidget);
  });

  testWidgets('la place est réservée : les offres ne bougent pas à l’arrivée', (
    tester,
  ) async {
    network.gate = Completer();
    await pumpApp(tester);
    await openList(tester);
    expect(find.text('Publicité'), findsOneWidget);
    final before = tester.getTopLeft(find.text('Avis numéro 2'));
    network.gate!.complete();
    await tester.pumpAndSettle();
    expect(find.textContaining('Annonce'), findsOneWidget);
    expect(tester.getTopLeft(find.text('Avis numéro 2')), before);
  });

  testWidgets('sous la page de démarrage, l’annonce n’est pas montrée', (
    tester,
  ) async {
    await pumpApp(tester, splash: const Duration(seconds: 2));
    await tester.pump(const Duration(seconds: 1));
    expect(network.ads, hasLength(1));
    expect(find.text('Annonce 0', skipOffstage: false), findsNothing);
    await tester.pump(const Duration(seconds: 2));
    await tester.pumpAndSettle();
    expect(find.text('Annonce 0'), findsOneWidget);
  });

  testWidgets('faire défiler ne redemande pas une annonce déjà chargée', (
    tester,
  ) async {
    api.noticeCount = 20;
    await pumpApp(tester, height: 500);
    await openList(tester);
    final list = tester.state<ScrollableState>(
      find.descendant(
        of: find.byType(CustomScrollView),
        matching: find.byType(Scrollable),
      ),
    );
    list.position.jumpTo(200);
    await tester.pumpAndSettle();
    final asked = network.badges.length;
    list.position.jumpTo(list.position.maxScrollExtent);
    await tester.pumpAndSettle();
    list.position.jumpTo(200);
    await tester.pumpAndSettle();
    expect(network.badges.length, lessThanOrEqualTo(asked + 1));
    expect(network.ads.any((ad) => ad.disposed), isFalse);
  });

  testWidgets('une annonce de plus d’une heure est remplacée', (tester) async {
    var now = DateTime(2026, 12, 30, 12);
    final account = AccountController(api.client, store);
    await account.start();
    final ads = NetworkAds(network, account);
    await tester.pump();
    final slots = NetworkAdSlots(network, ads, now: () => now);
    await slots.load(0, badge: 'Pub', label: 'Publicité');

    now = now.add(const Duration(minutes: 59));
    slots.refresh();
    expect(slots.ad(0), isNotNull);
    now = now.add(const Duration(minutes: 2));
    slots.refresh();
    expect(slots.ad(0), isNull);
    await tester.pump();
    expect(network.ads.single.disposed, isTrue);
    slots.dispose();
    ads.dispose();
    account.dispose();
  });

  testWidgets('sans consentement, aucune annonce ; il est redemandé ensuite', (
    tester,
  ) async {
    network.ready = false;
    await pumpApp(tester);
    await openList(tester);
    expect(find.byType(NetworkAdCard), findsNothing);
    expect(network.badges, isEmpty);
    network.ready = true;
    await pullToRefresh(tester);
    expect(find.textContaining('Annonce'), findsOneWidget);
  });

  testWidgets('les choix publicitaires se revoient là où la loi l’exige', (
    tester,
  ) async {
    Future<void> openSettings() async {
      await tester.tap(find.text('Profil').last);
      await tester.pumpAndSettle();
      await tester.tap(find.text('Paramètres'));
      await tester.pumpAndSettle();
    }

    network.options = true;
    await pumpApp(tester);
    await openSettings();
    // La personne retire son accord.
    network.ready = false;
    await tester.tap(find.text('Choix publicitaires'));
    await tester.pumpAndSettle();
    expect(network.privacyShown, 1);
    await tester.tap(find.byType(BackButton).last);
    await tester.pumpAndSettle();
    await openList(tester);
    expect(find.byType(NetworkAdCard), findsNothing);
    expect(network.ads.every((ad) => ad.disposed), isTrue);
  });

  testWidgets('ailleurs, les paramètres n’en parlent pas', (tester) async {
    await pumpApp(tester);
    await tester.tap(find.text('Profil').last);
    await tester.pumpAndSettle();
    await tester.tap(find.text('Paramètres'));
    await tester.pumpAndSettle();
    expect(find.text('Confidentialité'), findsOneWidget);
    expect(find.text('Choix publicitaires'), findsNothing);
  });

  testWidgets('petit écran et grands caractères : rien ne déborde', (
    tester,
  ) async {
    tester.platformDispatcher.textScaleFactorTestValue = 2;
    addTearDown(tester.platformDispatcher.clearTextScaleFactorTestValue);
    await pumpApp(tester, width: 320, height: 3000);
    expect(find.text('Annonce 0'), findsOneWidget);
  });
}
