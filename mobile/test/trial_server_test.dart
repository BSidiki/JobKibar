import 'package:flutter_test/flutter_test.dart';
import 'package:jobkibar/app.dart';
import 'package:jobkibar/trial_server.dart';
import 'package:material_ui/material_ui.dart';
import 'package:shared_preferences/shared_preferences.dart';

import 'fake_api.dart';
import 'screen.dart';

void main() {
  test('complète une adresse courte et refuse le reste', () {
    expect('${parseTrialAddress(' 10.0.0.5 ')}', 'http://10.0.0.5:18080');
    expect('${parseTrialAddress('10.0.0.5:8080')}', 'http://10.0.0.5:8080');
    expect(
      '${parseTrialAddress('http://10.0.0.5:18080/api/v1/health')}',
      'http://10.0.0.5:18080',
    );
    expect('${parseTrialAddress('https://essai.test')}', 'https://essai.test');
    expect(parseTrialAddress(''), isNull);
    expect(parseTrialAddress('ftp://10.0.0.5'), isNull);
    expect(parseTrialAddress('10.0.0.5:port'), isNull);
  });

  test('le choix est retenu jusqu’à un APK d’une autre adresse', () async {
    SharedPreferences.setMockInitialValues({});
    final preferences = await SharedPreferences.getInstance();
    final built = Uri.parse('http://10.0.0.1:18080');
    final chosen = Uri.parse('http://10.0.0.5:18080');
    expect(TrialServer(preferences, built).address, built);
    await TrialServer(preferences, built).save(chosen);
    expect(TrialServer(preferences, built).address, chosen);
    final other = Uri.parse('http://10.0.0.9:18080');
    expect(TrialServer(preferences, other).address, other);
  });

  Future<void> openProfile(
    WidgetTester tester, {
    ValueChanged<Uri>? onServerChanged,
  }) async {
    usePhone(tester);
    await tester.pumpWidget(
      JobKibarApp(
        api: FakeApi().client,
        sessionStore: MemorySessionStore(),
        deviceFiles: MemoryDeviceFiles(),
        share: (_) async {},
        openLink: (_) async => true,
        onServerChanged: onServerChanged,
      ),
    );
    await tester.pumpAndSettle();
    await tester.tap(find.text('Profil'));
    await tester.pumpAndSettle();
    await tester.tap(find.text('Paramètres'));
    await tester.pumpAndSettle();
  }

  testWidgets('n’enregistre qu’une adresse où l’API répond', (tester) async {
    final changes = <Uri>[];
    await openProfile(tester, onServerChanged: changes.add);
    await tester.tap(find.text('Serveur d’essai'));
    await tester.pumpAndSettle();

    Future<void> submit(String address) async {
      await tester.enterText(find.byType(TextField), address);
      await tester.tap(find.text('Vérifier et utiliser'));
      await tester.pump();
      await tester.pump(const Duration(milliseconds: 300));
    }

    await submit('ftp://10.0.0.5');
    expect(find.textContaining('Adresse incorrecte'), findsOneWidget);
    await submit('10.0.0.6');
    expect(
      find.textContaining('http://10.0.0.6:18080 ne répond pas'),
      findsOneWidget,
    );
    expect(changes, isEmpty);
    await submit('10.0.0.5');
    expect(changes, [Uri.parse('http://10.0.0.5:18080')]);
  });

  testWidgets('absent d’une version de production', (tester) async {
    await openProfile(tester);
    expect(find.text('Serveur d’essai'), findsNothing);
  });
}
