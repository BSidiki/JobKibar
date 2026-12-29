import 'package:material_ui/material_ui.dart';

/// Couleurs communes avec l'administration web (admin-web/src/styles.css).
abstract final class JobKibarColors {
  static const ink = Color(0xFF18241F);
  static const muted = Color(0xFF56645D);
  static const line = Color(0xFFDDE3E0);
  static const background = Color(0xFFF5F7F6);
  static const primary = Color(0xFF17513F);
  static const primarySoft = Color(0xFFE3EFEA);
  static const sponsored = Color(0xFFFDF8EC);
  static const sponsoredLine = Color(0xFFE6D9B8);
  static const sponsoredInk = Color(0xFF6B4A00);
  static const urgent = Color(0xFFA32C1E);
}

ThemeData jobKibarTheme() {
  final colors =
      ColorScheme.fromSeed(
        seedColor: JobKibarColors.primary,
        dynamicSchemeVariant: DynamicSchemeVariant.fidelity,
      ).copyWith(
        primary: JobKibarColors.primary,
        onPrimary: Colors.white,
        surface: Colors.white,
        onSurface: JobKibarColors.ink,
        onSurfaceVariant: JobKibarColors.muted,
        outlineVariant: JobKibarColors.line,
        secondaryContainer: JobKibarColors.primarySoft,
        onSecondaryContainer: JobKibarColors.primary,
        error: JobKibarColors.urgent,
      );
  const buttonShape = RoundedRectangleBorder(
    borderRadius: BorderRadius.all(Radius.circular(8)),
  );
  return ThemeData(
    colorScheme: colors,
    scaffoldBackgroundColor: JobKibarColors.background,
    appBarTheme: const AppBarTheme(
      backgroundColor: JobKibarColors.primary,
      foregroundColor: Colors.white,
      centerTitle: false,
    ),
    filledButtonTheme: FilledButtonThemeData(
      style: FilledButton.styleFrom(
        minimumSize: const Size(64, 48),
        shape: buttonShape,
      ),
    ),
    outlinedButtonTheme: OutlinedButtonThemeData(
      style: OutlinedButton.styleFrom(
        minimumSize: const Size(64, 48),
        shape: buttonShape,
      ),
    ),
    inputDecorationTheme: const InputDecorationThemeData(
      filled: true,
      fillColor: Colors.white,
      border: OutlineInputBorder(
        borderRadius: BorderRadius.all(Radius.circular(8)),
      ),
    ),
  );
}
