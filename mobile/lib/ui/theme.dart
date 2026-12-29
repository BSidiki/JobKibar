import 'package:material_ui/material_ui.dart';

import 'brand/icons.dart';

/// Couleurs relevées sur les maquettes de l'identité visuelle.
abstract final class JobKibarColors {
  static const white = Color(0xFFFFFFFF);
  static const inkGreen = Color(0xFF0C2E1F);
  static const ink = Color(0xFF12161C);
  static const text = Color(0xFF2F3640);
  static const muted = Color(0xFF5B6470);
  static const line = Color(0xFFE6EAED);
  static const border = Color(0xFFCFD7DF);
  static const chip = Color(0xFFEDF0F2);
  static const ivory = Color(0xFFFDF9F3);
  static const primary = Color(0xFF015E2F);
  static const primaryDark = Color(0xFF01502C);
  static const primarySoft = Color(0xFFE5F1EA);
  static const verified = Color(0xFF0A7A33);
  static const red = Color(0xFFC50011);
  static const gold = Color(0xFFFCC104);
  static const adTag = Color(0xFFFDD604);
  static const adLight = Color(0xFFFFF6DA);
  static const adDeep = Color(0xFFFDBE3B);
  static const orange = Color(0xFFF07A0A);
  static const selected = Color(0xFFFFF3BF);
  static const contest = Color(0xFF015DC6);
  static const briefcase = Color(0xFF0B8A2B);
  static const trophy = Color(0xFF1F7AD6);
  static const coins = Color(0xFFF7A511);
  static const link = Color(0xFF0B63D1);
  static const placeholder = Color(0xFF3E4A5E);
}

/// Titres en Montserrat, boutons et menus en Poppins, texte en Roboto.
ThemeData jobKibarTheme() {
  const colors = ColorScheme.light(
    primary: JobKibarColors.primary,
    onPrimary: Colors.white,
    primaryContainer: JobKibarColors.primarySoft,
    onPrimaryContainer: JobKibarColors.primaryDark,
    secondary: JobKibarColors.red,
    onSecondary: Colors.white,
    secondaryContainer: JobKibarColors.primarySoft,
    onSecondaryContainer: JobKibarColors.primaryDark,
    error: JobKibarColors.red,
    onError: Colors.white,
    onSurface: JobKibarColors.ink,
    onSurfaceVariant: JobKibarColors.muted,
    surfaceContainerHighest: JobKibarColors.chip,
    outline: JobKibarColors.border,
    outlineVariant: JobKibarColors.line,
  );
  TextStyle title(double size, [double height = 1.25]) => TextStyle(
    fontFamily: 'Montserrat',
    fontWeight: FontWeight.w700,
    fontSize: size,
    height: height,
    letterSpacing: -0.2,
    color: JobKibarColors.ink,
  );
  TextStyle body(double size, [Color color = JobKibarColors.ink]) =>
      TextStyle(fontSize: size, height: 1.45, letterSpacing: 0, color: color);
  const button = TextStyle(
    fontFamily: 'Poppins',
    fontWeight: FontWeight.w600,
    fontSize: 16,
    letterSpacing: 0,
  );
  const menu = TextStyle(
    fontFamily: 'Poppins',
    fontWeight: FontWeight.w500,
    fontSize: 14,
    letterSpacing: 0,
  );
  const field = OutlineInputBorder(
    borderRadius: BorderRadius.all(Radius.circular(12)),
    borderSide: BorderSide(color: JobKibarColors.border),
  );
  return ThemeData(
    colorScheme: colors,
    fontFamily: 'Roboto',
    scaffoldBackgroundColor: Colors.white,
    textTheme: TextTheme(
      headlineSmall: title(23),
      titleLarge: title(18.5),
      titleMedium: title(15.5, 1.3),
      titleSmall: title(14, 1.3),
      bodyLarge: body(16),
      bodyMedium: body(15.5),
      bodySmall: body(13, JobKibarColors.muted),
      labelLarge: menu,
    ),
    dividerTheme: const DividerThemeData(
      color: JobKibarColors.line,
      thickness: 1,
      space: 1,
    ),
    actionIconTheme: ActionIconThemeData(
      backButtonIconBuilder: (_) => const JkIcon(JkIcons.chevronLeft),
      closeButtonIconBuilder: (_) => const JkIcon(JkIcons.close),
    ),
    iconTheme: const IconThemeData(color: JobKibarColors.ink),
    appBarTheme: AppBarTheme(
      backgroundColor: Colors.white,
      surfaceTintColor: Colors.transparent,
      foregroundColor: JobKibarColors.ink,
      scrolledUnderElevation: 0,
      centerTitle: true,
      titleTextStyle: title(20),
    ),
    filledButtonTheme: FilledButtonThemeData(
      style: FilledButton.styleFrom(
        minimumSize: const Size(64, 54),
        shape: const StadiumBorder(),
        textStyle: button,
      ),
    ),
    outlinedButtonTheme: OutlinedButtonThemeData(
      style: OutlinedButton.styleFrom(
        minimumSize: const Size(64, 50),
        shape: const StadiumBorder(),
        side: const BorderSide(color: JobKibarColors.primary),
        textStyle: button,
      ),
    ),
    textButtonTheme: TextButtonThemeData(
      style: TextButton.styleFrom(textStyle: menu),
    ),
    menuButtonTheme: const MenuButtonThemeData(
      style: ButtonStyle(textStyle: WidgetStatePropertyAll(menu)),
    ),
    checkboxTheme: const CheckboxThemeData(
      side: BorderSide(color: JobKibarColors.ink, width: 1.8),
      shape: RoundedRectangleBorder(
        borderRadius: BorderRadius.all(Radius.circular(5)),
      ),
    ),
    listTileTheme: const ListTileThemeData(iconColor: JobKibarColors.ink),
    snackBarTheme: const SnackBarThemeData(
      behavior: SnackBarBehavior.floating,
      backgroundColor: JobKibarColors.ink,
      contentTextStyle: TextStyle(fontSize: 14, color: Colors.white),
    ),
    dialogTheme: DialogThemeData(
      backgroundColor: Colors.white,
      titleTextStyle: title(18),
    ),
    bottomSheetTheme: const BottomSheetThemeData(
      backgroundColor: Colors.white,
      surfaceTintColor: Colors.transparent,
    ),
    switchTheme: SwitchThemeData(
      trackColor: WidgetStateProperty.resolveWith(
        (states) => states.contains(WidgetState.selected)
            ? JobKibarColors.primary
            : JobKibarColors.border,
      ),
      thumbColor: const WidgetStatePropertyAll(Colors.white),
      trackOutlineColor: const WidgetStatePropertyAll(Colors.transparent),
    ),
    inputDecorationTheme: const InputDecorationThemeData(
      filled: true,
      fillColor: Colors.white,
      border: field,
      enabledBorder: field,
    ),
  );
}
