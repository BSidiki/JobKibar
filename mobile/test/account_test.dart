import 'dart:async';
import 'dart:convert';

import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:jobkibar/app.dart';
import 'package:jobkibar/data/account_controller.dart';
import 'package:jobkibar/data/api_client.dart';
import 'package:material_ui/material_ui.dart';

import 'fake_api.dart';
import 'screen.dart';

const _email = 'awa@exemple.test';
const _password = 'motdepas';

Matcher _failsWith(ApiFailure failure) => throwsA(
  isA<ApiException>().having((error) => error.failure, 'failure', failure),
);

void main() {
  late FakeApi api;
  late MemorySessionStore store;

  setUp(() {
    api = FakeApi();
    store = MemorySessionStore();
  });

  int refreshCount() =>
      api.requests.where((uri) => uri.path.endsWith('/auth/refresh')).length;

  group('session', () {
    late AccountController account;

    setUp(() async {
      account = AccountController(api.client, store);
      await account.register(_email, _password);
    });

    /// L'application est fermée, puis rouverte.
    Future<AccountController> reopen() async {
      final next = AccountController(api.client, store);
      await next.start();
      return next;
    }

    test('le mot de passe n’est jamais conservé sur le téléphone', () {
      expect(jsonDecode(store.value!), {
        'email': _email,
        'emailVerified': false,
        'refreshToken': api.refreshToken,
      });
    });

    test('la session et les favoris reviennent à la réouverture', () async {
      await account.setFavorite('1', true);
      final next = await reopen();
      expect(next.email, _email);
      expect(next.isFavorite('1'), isTrue);
    });

    test('hors ligne, la session est gardée puis reprise', () async {
      await account.setFavorite('1', true);
      api.forcedStatus = 0;
      final next = await reopen();
      expect(next.signedIn, isTrue);
      expect(store.value, isNotNull);
      api.forcedStatus = null;
      await next.loadFavorites();
      expect(next.isFavorite('1'), isTrue);
    });

    test('un stockage illisible ne bloque pas l’application', () async {
      store.value = '{abîmé';
      expect((await reopen()).signedIn, isFalse);
    });

    test('un jeton retiré n’est renouvelé qu’une fois à la fois', () async {
      api.accessToken = 'autre';
      await Future.wait([
        account.setFavorite('0', true),
        account.setFavorite('1', true),
        account.loadFavorites(),
      ]);
      expect(refreshCount(), 1);
      expect(api.favorites, unorderedEquals(['0', '1']));
    });

    test('une session fermée par le serveur est oubliée', () async {
      api
        ..accessToken = null
        ..refreshToken = null;
      await expectLater(
        account.setFavorite('1', true),
        _failsWith(ApiFailure.unauthorized),
      );
      expect(account.signedIn, isFalse);
      expect(account.isFavorite('1'), isFalse);
      expect(store.value, isNull);
    });

    test('se déconnecter fonctionne hors ligne', () async {
      api.forcedStatus = 0;
      await account.signOut();
      expect(account.signedIn, isFalse);
      expect(store.value, isNull);
    });

    test('se déconnecter pendant un renouvellement reste définitif', () async {
      final slow = Completer<void>();
      api.accessToken = 'autre';
      api.gate = (uri) async {
        if (uri.path.endsWith('/auth/refresh')) await slow.future;
      };
      final change = expectLater(
        account.setFavorite('1', true),
        _failsWith(ApiFailure.unauthorized),
      );
      await pumpEventQueue();
      await account.signOut();
      slow.complete();
      await change;
      expect(account.signedIn, isFalse);
      expect(store.value, isNull);
    });

    test('un favori refusé par le réseau revient à son état', () async {
      api.forcedStatus = 0;
      final change = account.setFavorite('1', true);
      expect(account.isFavorite('1'), isTrue);
      await expectLater(change, _failsWith(ApiFailure.offline));
      expect(account.isFavorite('1'), isFalse);
    });

    test('une liste demandée avant un ajout ne l’efface pas', () async {
      final slow = Completer<void>();
      api.gate = (uri) async {
        if (uri.path.endsWith('/ids')) await slow.future;
      };
      final loading = account.loadFavorites();
      await account.setFavorite('1', true);
      api.favorites.clear();
      slow.complete();
      await loading;
      expect(account.isFavorite('1'), isTrue);
    });

    test('tous les favoris sont lus, page après page', () async {
      api.favorites.addAll([for (var id = 0; id < 150; id++) '$id']);
      expect(await account.favorites(), hasLength(150));
    });

    test('l’adresse vérifiée le reste à la réouverture', () async {
      expect(await account.requestEmailVerification('fr'), isTrue);
      await account.verifyEmail(FakeApi.emailCode);
      api.forcedStatus = 0;
      expect((await reopen()).emailVerified, isTrue);
    });

    test(
      'une session enregistrée par une ancienne version se rouvre',
      () async {
        store.value = jsonEncode({
          'email': _email,
          'refreshToken': api.refreshToken,
        });
        api.forcedStatus = 0;
        final next = await reopen();
        expect(next.signedIn, isTrue);
        expect(next.emailVerified, isFalse);
      },
    );

    test('après un changement de mot de passe, la session continue', () async {
      await expectLater(
        account.changePassword('mauvais', 'nouveau8'),
        throwsA(
          isA<ApiException>().having(
            (error) => error.reason,
            'reason',
            'WrongPassword',
          ),
        ),
      );
      await account.changePassword(_password, 'nouveau8');
      await account.setFavorite('1', true);
      expect(refreshCount(), 0);
      expect((await reopen()).isFavorite('1'), isTrue);
    });
  });

  group('écrans', () {
    Future<void> pumpApp(WidgetTester tester, {String language = 'fr'}) async {
      usePhone(tester);
      await tester.pumpWidget(
        JobKibarApp(
          api: api.client,
          sessionStore: store,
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

    Future<void> fill(WidgetTester tester, List<String> values) async {
      for (final (index, value) in values.indexed) {
        await tester.enterText(find.byType(TextFormField).at(index), value);
      }
      await tester.pumpAndSettle();
    }

    Future<void> signIn() async {
      final account = AccountController(api.client, store);
      await account.register(_email, _password);
      account.dispose();
    }

    testWidgets('sans compte, rien n’est demandé pour consulter', (
      tester,
    ) async {
      await pumpApp(tester);
      expect(find.text('Avis numéro 0'), findsOneWidget);
      expect(
        api.requests.every((uri) => uri.path.contains('/public/')),
        isTrue,
      );
    });

    testWidgets('le premier favori crée le compte, puis s’ajoute seul', (
      tester,
    ) async {
      await pumpApp(tester);
      await tap(tester, find.byTooltip('Ajouter aux favoris').at(1));
      expect(find.text('Créer un compte'), findsOneWidget);
      await tap(tester, find.text('Créer mon compte'));
      expect(find.text('Saisissez une adresse e-mail valide.'), findsOneWidget);
      expect(api.accounts, isEmpty);
      await fill(tester, ['', ' $_email ', 'court']);
      await tap(tester, find.text('Créer mon compte'));
      expect(find.textContaining('entre 8 et 72'), findsOneWidget);
      await fill(tester, [' Awa ', ' $_email ', _password]);
      await tap(tester, find.text('Créer mon compte'));
      expect(api.accounts, {_email: _password});
      expect(api.favorites, ['1']);
      expect(find.byTooltip('Retirer des favoris'), findsOneWidget);
      expect(find.text('Bonjour Awa ! 👋'), findsOneWidget);
    });

    testWidgets('le prénom se change et s’efface', (tester) async {
      await signIn();
      await pumpApp(tester);
      expect(find.text('Bonjour ! 👋'), findsOneWidget);
      await tap(tester, find.text('Profil'));
      await tap(tester, find.text('Mon prénom'));
      await fill(tester, ['Mariam']);
      await tap(tester, find.widgetWithText(FilledButton, 'Enregistrer'));
      await tap(tester, find.text('Accueil'));
      expect(find.text('Bonjour Mariam ! 👋'), findsOneWidget);
      expect(jsonDecode(store.value!)['name'], 'Mariam');
      await tap(tester, find.text('Profil'));
      await tap(tester, find.text('Mon prénom'));
      await fill(tester, ['']);
      await tap(tester, find.widgetWithText(FilledButton, 'Enregistrer'));
      await tap(tester, find.text('Accueil'));
      expect(find.text('Bonjour ! 👋'), findsOneWidget);
    });

    testWidgets('renoncer à l’inscription n’ajoute rien', (tester) async {
      await pumpApp(tester);
      await tap(tester, find.text('Favoris'));
      await tap(tester, find.text('Créer un compte'));
      await tap(tester, find.byType(CloseButton));
      await tap(tester, find.text('Accueil'));
      expect(find.text('Avis numéro 0'), findsOneWidget);
      expect(store.value, isNull);
    });

    testWidgets('adresse déjà prise, puis connexion refusée et réussie', (
      tester,
    ) async {
      api.accounts[_email] = _password;
      await pumpApp(tester);
      await tap(tester, find.text('Profil'));
      await tap(tester, find.text('Créer un compte'));
      await fill(tester, ['', _email, 'autre-mot']);
      await tap(tester, find.text('Créer mon compte'));
      expect(find.textContaining('existe déjà'), findsOneWidget);
      await tap(tester, find.text('J’ai déjà un compte'));
      await tap(tester, find.widgetWithText(FilledButton, 'Se connecter'));
      expect(find.textContaining('mot de passe incorrect'), findsOneWidget);
      await fill(tester, [_email, _password]);
      await tap(tester, find.widgetWithText(FilledButton, 'Se connecter'));
      expect(find.text(_email), findsOneWidget);
    });

    testWidgets('la liste des favoris explique les avis indisponibles', (
      tester,
    ) async {
      await signIn();
      api.favorites.addAll(['0', '1', '2']);
      api.expired.add('1');
      api.withdrawn.add('2');
      await pumpApp(tester);
      await tap(tester, find.text('Favoris'));
      expect(find.text('Avis numéro 0'), findsOneWidget);
      expect(find.text('Offre expirée'), findsOneWidget);
      expect(find.textContaining('a été retiré'), findsOneWidget);
      // Un avis expiré ne s'ouvre plus.
      await tap(tester, find.text('Avis numéro 1'));
      expect(find.text('Mes favoris'), findsOneWidget);
      await tap(tester, find.byTooltip('Retirer des favoris').last);
      await tap(tester, find.byTooltip('Retirer des favoris').last);
      expect(api.favorites, ['0']);
      expect(find.text('Offre expirée'), findsNothing);
      await tap(tester, find.text('Avis numéro 0'));
      await tap(tester, find.byTooltip('Retirer des favoris'));
      expect(api.favorites, isEmpty);
    });

    testWidgets('un favori impossible hors ligne est signalé', (tester) async {
      await signIn();
      await pumpApp(tester);
      api.forcedStatus = 0;
      await tap(tester, find.byTooltip('Ajouter aux favoris').first);
      expect(find.textContaining('Impossible de joindre'), findsOneWidget);
      expect(find.byTooltip('Retirer des favoris'), findsNothing);
    });

    testWidgets('supprimer son compte exige le mot de passe', (tester) async {
      await signIn();
      await pumpApp(tester);
      await tap(tester, find.text('Profil'));
      await tap(tester, find.text('Supprimer mon compte'));
      await fill(tester, ['mauvais']);
      final button = find.widgetWithText(FilledButton, 'Supprimer mon compte');
      await tap(tester, button);
      expect(
        find.text('Le mot de passe actuel est incorrect.'),
        findsOneWidget,
      );
      await fill(tester, [_password]);
      await tap(tester, button);
      expect(find.text('Votre compte a été supprimé.'), findsOneWidget);
      expect(find.text('Créer un compte'), findsOneWidget);
      expect(api.accounts, isEmpty);
      expect(store.value, isNull);
    });

    testWidgets('changer son mot de passe, puis se déconnecter', (
      tester,
    ) async {
      await signIn();
      await pumpApp(tester);
      await tap(tester, find.text('Profil'));
      await tap(tester, find.text('Changer mon mot de passe'));
      await fill(tester, [_password, 'nouveau8']);
      await tap(
        tester,
        find.widgetWithText(FilledButton, 'Changer mon mot de passe'),
      );
      expect(find.text('Mot de passe changé.'), findsOneWidget);
      expect(api.accounts[_email], 'nouveau8');
      await tap(tester, find.text('Se déconnecter'));
      expect(find.text('Créer un compte'), findsOneWidget);
      expect(api.refreshToken, isNull);
    });

    testWidgets(
      'mot de passe oublié : le code reconnecte et le favori s’ajoute',
      (tester) async {
        api.accounts[_email] = _password;
        await pumpApp(tester);
        await tap(tester, find.byTooltip('Ajouter aux favoris').at(1));
        expect(find.text('Mot de passe oublié ?'), findsNothing);
        await tap(tester, find.text('J’ai déjà un compte'));
        await fill(tester, [' $_email ']);
        await tap(tester, find.text('Mot de passe oublié ?'));
        await tap(tester, find.text('Recevoir un code'));
        expect(api.emails, ['$_email fr']);
        expect(find.textContaining('Si $_email a un compte'), findsOneWidget);

        final save = find.text('Enregistrer et me connecter');
        await fill(tester, ['12', 'nouveau8']);
        await tap(tester, save);
        expect(find.text('Saisissez les 6 chiffres du code.'), findsOneWidget);
        await fill(tester, ['999999', 'nouveau8']);
        await tap(tester, save);
        expect(find.textContaining('n’est plus valable'), findsOneWidget);
        await tap(tester, find.text('Renvoyer un code'));
        expect(api.emails, hasLength(2));
        expect(find.textContaining('Seul le dernier code'), findsOneWidget);
        ScaffoldMessenger.of(tester.element(save)).clearSnackBars();
        await tester.pumpAndSettle();

        await fill(tester, [FakeApi.emailCode, 'nouveau8']);
        await tap(tester, save);
        expect(find.text('Avis numéro 0'), findsOneWidget);
        expect(api.accounts[_email], 'nouveau8');
        expect(api.favorites, ['1']);
      },
    );

    testWidgets('demander un code hors ligne est signalé', (tester) async {
      await pumpApp(tester);
      await tap(tester, find.text('Profil'));
      await tap(tester, find.text('Créer un compte'));
      await tap(tester, find.text('J’ai déjà un compte'));
      await tap(tester, find.text('Mot de passe oublié ?'));
      await tap(tester, find.text('Recevoir un code'));
      expect(find.text('Saisissez une adresse e-mail valide.'), findsOneWidget);
      await fill(tester, [_email]);
      api.forcedStatus = 0;
      await tap(tester, find.text('Recevoir un code'));
      expect(find.textContaining('Impossible de joindre'), findsOneWidget);
    });

    testWidgets('vérifier son adresse, en anglais', (tester) async {
      await signIn();
      await pumpApp(tester, language: 'en');
      await tap(tester, find.text('Profile'));
      expect(find.text('Address not verified'), findsOneWidget);
      await tap(tester, find.text('Verify my address'));
      await tap(tester, find.text('Send me a code'));
      expect(api.emails, ['$_email en']);
      await fill(tester, ['999999']);
      final verify = find.widgetWithText(FilledButton, 'Verify my address');
      await tap(tester, verify);
      expect(find.textContaining('no longer valid'), findsOneWidget);
      api.forcedStatus = 429;
      await tap(tester, find.text('Send another code'));
      expect(find.textContaining('Wait one minute'), findsOneWidget);
      ScaffoldMessenger.of(tester.element(verify)).clearSnackBars();
      api.forcedStatus = null;
      await fill(tester, [FakeApi.emailCode]);
      await tap(tester, verify);
      expect(find.text('Address verified'), findsWidgets);
      expect(find.text('Verify my address'), findsNothing);
    });

    testWidgets('une adresse vérifiée ailleurs n’est pas redemandée', (
      tester,
    ) async {
      await signIn();
      await pumpApp(tester);
      await tap(tester, find.text('Profil'));
      await tap(tester, find.text('Vérifier mon adresse'));
      api.emailVerified = true;
      await tap(tester, find.text('Recevoir un code'));
      expect(api.emails, isEmpty);
      expect(find.text('Adresse vérifiée'), findsWidgets);
    });

    testWidgets('petit écran et grands caractères : rien ne déborde', (
      tester,
    ) async {
      tester.view.physicalSize = const Size(320, 568);
      tester.view.devicePixelRatio = 1;
      tester.platformDispatcher.textScaleFactorTestValue = 2;
      addTearDown(tester.view.reset);
      addTearDown(tester.platformDispatcher.clearTextScaleFactorTestValue);
      await pumpApp(tester);
      await tap(tester, find.text('Profil'));
      await tap(tester, find.text('Créer un compte'));
      await fill(tester, ['', _email, 'court']);
      await tap(tester, find.text('Créer mon compte'));
      await fill(tester, ['', _email, _password]);
      await tap(tester, find.text('Créer mon compte'));
      api.favorites.addAll(['1', '2']);
      api
        ..expired.add('1')
        ..withdrawn.add('2');
      await tap(tester, find.text('Favoris'));
      expect(find.text('Avis numéro 1'), findsOneWidget);
      await tap(tester, find.text('Profil'));
      await tap(tester, find.text('Vérifier mon adresse'));
      await tap(tester, find.text('Recevoir un code'));
      expect(find.byType(TextFormField), findsOneWidget);
      await tap(tester, find.byType(BackButton));
      final delete = find.text('Supprimer mon compte');
      await tester.scrollUntilVisible(
        delete,
        100,
        scrollable: find.byType(Scrollable).first,
      );
      await tap(tester, delete);
      expect(find.byType(TextFormField), findsOneWidget);
      await tap(tester, find.byType(BackButton));
      await tester.scrollUntilVisible(
        find.text('Se déconnecter'),
        100,
        scrollable: find.byType(Scrollable).first,
      );
      await tap(tester, find.text('Se déconnecter'));
      await tap(tester, find.text('Créer un compte'));
      await tap(tester, find.text('J’ai déjà un compte'));
      await tap(tester, find.text('Mot de passe oublié ?'));
      await fill(tester, [_email]);
      await tap(tester, find.text('Recevoir un code'));
      expect(find.byType(TextFormField), findsNWidgets(2));
    });
  });

  test('le jeton n’est envoyé qu’aux routes du compte', () async {
    final authorizations = <String, String?>{};
    final client = ApiClient(
      Uri.parse('https://api.exemple.test'),
      httpClient: _Recorder((request) {
        authorizations[request.url.path] = request.headers['Authorization'];
      }),
    );
    await expectLater(client.countries(), throwsA(isA<ApiException>()));
    await expectLater(
      client.favoriteIds('jeton'),
      throwsA(isA<ApiException>()),
    );
    expect(authorizations, {
      '/api/v1/public/countries': null,
      '/api/v1/candidate/favorites/ids': 'Bearer jeton',
    });
  });
}

class _Recorder extends http.BaseClient {
  _Recorder(this._record);

  final void Function(http.BaseRequest request) _record;

  @override
  Future<http.StreamedResponse> send(http.BaseRequest request) async {
    _record(request);
    return http.StreamedResponse(const Stream.empty(), 500);
  }
}
