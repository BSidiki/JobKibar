import 'dart:convert';
import 'dart:io';
import 'dart:typed_data';

import 'package:flutter_test/flutter_test.dart';
import 'package:jobkibar/app.dart';
import 'package:jobkibar/data/account_controller.dart';
import 'package:jobkibar/data/personal_files.dart';
import 'package:jobkibar/ui/settings_page.dart';
import 'package:material_ui/material_ui.dart';

import 'fake_api.dart';
import 'screen.dart';

const _email = 'awa@exemple.test';
const _password = 'motdepasse';

/// Image GIF d'un pixel.
final _photo = base64Decode(
  'R0lGODlhAQABAIAAAAAAAP///yH5BAEAAAAALAAAAAABAAEAAAIBRAA7',
);
final Uint8List _pdf = ascii.encode('%PDF-1.7 essai');

void main() {
  late FakeApi api;
  late MemorySessionStore store;
  late MemoryDeviceFiles device;
  Set<String>? savedCountries;

  setUp(() {
    api = FakeApi();
    store = MemorySessionStore();
    device = MemoryDeviceFiles();
    savedCountries = null;
  });

  Future<void> signIn() async {
    final account = AccountController(api.client, store);
    await account.register(_email, _password, termsVersion: 'essai');
    account.dispose();
  }

  Future<void> pumpApp(
    WidgetTester tester, {
    Set<String> countries = const {},
  }) async {
    usePhone(tester);
    await tester.pumpWidget(
      JobKibarApp(
        api: api.client,
        sessionStore: store,
        deviceFiles: device,
        initialCountries: countries,
        onCountriesChanged: (codes) => savedCountries = codes,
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

  testWidgets('la photo se choisit, puis se retire', (tester) async {
    await signIn();
    await pumpApp(tester);
    await tap(tester, find.text('Profil'));
    // Renoncer ne change rien.
    await tap(tester, find.byKey(const ValueKey('photo')));
    expect(device.stored, isEmpty);
    device.photo = _photo;
    await tap(tester, find.byKey(const ValueKey('photo')));
    expect(device.stored.keys, ['$_email/photo']);
    expect(find.byType(Image), findsOneWidget);
    await tap(tester, find.byKey(const ValueKey('photo')));
    await tap(tester, find.text('Retirer la photo'));
    expect(device.stored, isEmpty);
    expect(find.byType(Image), findsNothing);
  });

  testWidgets('le CV reste sur le téléphone : ajouter, partager, supprimer', (
    tester,
  ) async {
    await signIn();
    await pumpApp(tester);
    await tap(tester, find.text('Profil'));
    await tap(tester, find.text('Mon CV'));
    expect(find.textContaining('reste sur ce téléphone'), findsOneWidget);
    device.pdf = (name: 'photo.pdf', content: _photo);
    await tap(tester, find.text('Ajouter un PDF'));
    expect(find.textContaining('Choisissez un fichier PDF'), findsOneWidget);
    expect(device.stored, isEmpty);

    final requests = api.requests.length;
    device.pdf = (name: 'CV Awa.pdf', content: _pdf);
    await tap(tester, find.text('Ajouter un PDF'));
    expect(find.text('CV Awa.pdf'), findsOneWidget);
    await tap(tester, find.text('Partager'));
    expect(device.shared, ['CV Awa.pdf']);
    expect(api.requests.length, requests);
    await tap(tester, find.byTooltip('Supprimer'));
    expect(find.text('Ajouter un PDF'), findsOneWidget);
    expect(device.stored, isEmpty);
  });

  test('chaque compte ne voit que ses fichiers, relus à l’ouverture', () async {
    device
      ..photo = _photo
      ..pdf = (name: 'CV Awa.pdf', content: _pdf);
    final files = PersonalFiles(device);
    await files.open(_email);
    await files.choosePhoto();
    await files.chooseResume();
    await files.open('autre@exemple.test');
    expect(files.photo, isNull);
    expect(files.resume, isNull);
    await files.open(null);

    final reopened = PersonalFiles(device);
    await reopened.open(_email);
    expect(reopened.photo, _photo);
    expect(reopened.resume?.name, 'CV Awa.pdf');
    expect(reopened.resume?.content, _pdf);
  });

  testWidgets('supprimer le compte efface aussi la photo et le CV', (
    tester,
  ) async {
    device.stored['$_email/cv.pdf'] = _pdf;
    device.stored['autre@exemple.test/cv.pdf'] = _pdf;
    await signIn();
    await pumpApp(tester);
    await tap(tester, find.text('Profil'));
    await tap(tester, find.text('Mes informations'));
    await tap(tester, find.text('Supprimer mon compte'));
    await tester.enterText(find.byType(TextFormField), _password);
    await tap(
      tester,
      find.widgetWithText(FilledButton, 'Supprimer mon compte'),
    );
    expect(device.stored.keys, ['autre@exemple.test/cv.pdf']);
  });

  testWidgets('les pays choisis filtrent l’accueil et les offres', (
    tester,
  ) async {
    await pumpApp(tester, countries: {'ML'});
    expect(api.lastSearch['country'], ['ML']);
    await tap(tester, find.text('Stages'));
    expect(api.lastSearch['country'], ['ML']);
    expect(api.lastSearch['type'], ['STAGE']);

    await tap(tester, find.text('Profil'));
    await tap(tester, find.text('Paramètres'));
    expect(find.text('ML'), findsOneWidget);
    await tap(tester, find.text('Pays / Région'));
    await tap(tester, find.text('Tous les pays'));
    await tap(tester, find.text('Valider'));
    expect(savedCountries, isEmpty);
    expect(api.lastSearch, isNot(contains('country')));
  });

  testWidgets('les paramètres mènent aux textes et à la version', (
    tester,
  ) async {
    await pumpApp(tester);
    await tap(tester, find.text('Profil'));
    await tap(tester, find.text('Paramètres'));
    expect(find.text('Clair'), findsOneWidget);
    expect(find.text('Se déconnecter'), findsNothing);
    await tap(tester, find.text('Confidentialité'));
    expect(find.textContaining('Texte provisoire'), findsOneWidget);
    await tap(tester, find.byType(BackButton));
    await tap(tester, find.text('À propos de JobKibar'));
    expect(find.text('Version $appVersion'), findsOneWidget);
  });

  test('la version affichée est celle de l’application', () {
    expect(
      File('pubspec.yaml').readAsStringSync(),
      contains('version: $appVersion+'),
    );
  });

  testWidgets('petit écran et grands caractères : rien ne déborde', (
    tester,
  ) async {
    tester.view.physicalSize = const Size(320, 568);
    tester.view.devicePixelRatio = 1;
    tester.platformDispatcher.textScaleFactorTestValue = 2;
    addTearDown(tester.view.reset);
    addTearDown(tester.platformDispatcher.clearTextScaleFactorTestValue);
    api.premiumUntil = '2099-02-15T12:00:00Z';
    device.stored['$_email/cv.pdf'] = _pdf;
    await signIn();
    await pumpApp(tester);
    await tap(tester, find.text('Profil'));
    Future<void> open(String text) async {
      await tester.scrollUntilVisible(
        find.text(text),
        100,
        scrollable: find.byType(Scrollable).first,
      );
      await tap(tester, find.text(text));
    }

    await open('Mon CV');
    await tap(tester, find.byType(BackButton));
    await open('Paramètres');
    await open('À propos de JobKibar');
    await tap(tester, find.byType(BackButton));
    await open('Se déconnecter');
    expect(store.value, isNull);
  });
}
