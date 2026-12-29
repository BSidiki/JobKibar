import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';

/// Écran de téléphone, assez haut pour montrer les premières offres de l'accueil. Une taille déjà choisie par le test
/// est conservée.
void usePhone(WidgetTester tester) {
  if (tester.view.devicePixelRatio == 1) return;
  tester.view.physicalSize = const Size(400, 1200);
  tester.view.devicePixelRatio = 1;
  addTearDown(tester.view.reset);
}
