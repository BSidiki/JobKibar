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

/// Couleurs qui changent avec le thème ; [JobKibarColors] garde celles de l'identité visuelle, les mêmes partout.
@immutable
class JkPalette extends ThemeExtension<JkPalette> {
  const JkPalette._({
    required this.surface,
    required this.raised,
    required this.ink,
    required this.text,
    required this.muted,
    required this.line,
    required this.border,
    required this.chip,
    required this.bar,
    required this.tag,
    required this.primary,
    required this.primaryDark,
    required this.primarySoft,
    required this.typeTag,
    required this.verified,
    required this.red,
    required this.redSoft,
    required this.selected,
    required this.notice,
    required this.link,
    required this.placeholder,
    required this.info,
    required this.reminder,
    required this.novelty,
  });

  static const light = JkPalette._(
    surface: JobKibarColors.white,
    raised: JobKibarColors.white,
    ink: JobKibarColors.ink,
    text: JobKibarColors.text,
    muted: JobKibarColors.muted,
    line: JobKibarColors.line,
    border: JobKibarColors.border,
    chip: JobKibarColors.chip,
    bar: Color(0xFFFAFAFA),
    tag: Color(0xFFF0F0F0),
    primary: JobKibarColors.primary,
    primaryDark: JobKibarColors.primaryDark,
    primarySoft: JobKibarColors.primarySoft,
    typeTag: Color(0xFFD3F3DD),
    verified: JobKibarColors.verified,
    red: JobKibarColors.red,
    redSoft: Color(0xFFFFE3E3),
    selected: JobKibarColors.selected,
    notice: JobKibarColors.adLight,
    link: JobKibarColors.link,
    placeholder: JobKibarColors.placeholder,
    info: Color(0xFF1E6BF1),
    reminder: Color(0xFF4B2A7B),
    novelty: Color(0xFFA22BC4),
  );

  static const dark = JkPalette._(
    surface: Color(0xFF111714),
    raised: Color(0xFF1C2420),
    ink: Color(0xFFF1F4F2),
    text: Color(0xFFD3DAD6),
    muted: Color(0xFFA5AFA9),
    line: Color(0xFF2A332E),
    border: Color(0xFF6E7B74),
    chip: Color(0xFF26302B),
    bar: Color(0xFF171E1A),
    tag: Color(0xFF26302B),
    primary: Color(0xFF6FCF97),
    primaryDark: Color(0xFFA9E2C0),
    primarySoft: Color(0xFF17342A),
    typeTag: Color(0xFF17402C),
    verified: Color(0xFF62C98A),
    red: Color(0xFFFF8F87),
    redSoft: Color(0xFF47211F),
    selected: Color(0xFF3B3213),
    notice: Color(0xFF3B3213),
    link: Color(0xFF8ABBFF),
    placeholder: Color(0xFFA5AFA9),
    info: Color(0xFF7DAEFF),
    reminder: Color(0xFFB99AEB),
    novelty: Color(0xFFE08BF5),
  );

  /// Fond des pages, des listes et des barres.
  final Color surface;

  /// Fond de ce qui passe au-dessus d'une page : feuille, menu, fenêtre.
  final Color raised;
  final Color ink;
  final Color text;
  final Color muted;
  final Color line;
  final Color border;
  final Color chip;

  /// Barre des rubriques d'une fiche.
  final Color bar;
  final Color tag;

  /// Vert des textes et des pictogrammes. Un bouton plein garde [JobKibarColors.primary].
  final Color primary;
  final Color primaryDark;
  final Color primarySoft;
  final Color typeTag;
  final Color verified;
  final Color red;
  final Color redSoft;
  final Color selected;
  final Color notice;
  final Color link;
  final Color placeholder;
  final Color info;
  final Color reminder;
  final Color novelty;

  @override
  JkPalette copyWith() => this;

  /// Le changement de thème est immédiat.
  @override
  JkPalette lerp(JkPalette? other, double t) =>
      other == null || t < .5 ? this : other;
}

/// Téléphone à l'horizontale : la hauteur manque.
bool isShortScreen(BuildContext context) =>
    MediaQuery.sizeOf(context).height < 480;

extension JkThemeContext on BuildContext {
  JkPalette get jk => Theme.of(this).extension<JkPalette>() ?? JkPalette.light;
}

final _light = _build(Brightness.light);
final _dark = _build(Brightness.dark);

/// Rend le thème clair à ce qui garde un fond doré ou blanc dans les deux thèmes.
class LightSurface extends StatelessWidget {
  const LightSurface({super.key, required this.child});

  final Widget child;

  @override
  Widget build(BuildContext context) => Theme(
    data: _light,
    child: DefaultTextStyle.merge(
      style: const TextStyle(color: JobKibarColors.ink),
      child: child,
    ),
  );
}

ThemeData jobKibarTheme([Brightness brightness = Brightness.light]) =>
    brightness == Brightness.light ? _light : _dark;

/// Titres en Montserrat, boutons et menus en Poppins, texte en Roboto.
ThemeData _build(Brightness brightness) {
  final dark = brightness == Brightness.dark;
  final palette = dark ? JkPalette.dark : JkPalette.light;
  final colors = (dark ? const ColorScheme.dark() : const ColorScheme.light())
      .copyWith(
        primary: palette.primary,
        onPrimary: dark ? JobKibarColors.inkGreen : JobKibarColors.white,
        primaryContainer: palette.primarySoft,
        onPrimaryContainer: palette.primaryDark,
        secondary: palette.red,
        onSecondary: dark ? JobKibarColors.ink : JobKibarColors.white,
        secondaryContainer: palette.primarySoft,
        onSecondaryContainer: palette.primaryDark,
        error: palette.red,
        onError: dark ? JobKibarColors.ink : JobKibarColors.white,
        surface: palette.surface,
        onSurface: palette.ink,
        onSurfaceVariant: palette.muted,
        surfaceContainerLowest: dark ? palette.surface : null,
        surfaceContainerLow: dark ? palette.raised : null,
        surfaceContainer: dark ? palette.raised : null,
        surfaceContainerHigh: dark ? palette.raised : null,
        surfaceContainerHighest: palette.chip,
        outline: palette.border,
        outlineVariant: palette.line,
      );
  TextStyle title(double size, [double height = 1.25]) => TextStyle(
    fontFamily: 'Montserrat',
    fontWeight: FontWeight.w700,
    fontSize: size,
    height: height,
    letterSpacing: -0.2,
    color: palette.ink,
  );
  TextStyle body(double size, [Color? color]) => TextStyle(
    fontSize: size,
    height: 1.45,
    letterSpacing: 0,
    color: color ?? palette.ink,
  );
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
  final field = OutlineInputBorder(
    borderRadius: const BorderRadius.all(Radius.circular(12)),
    borderSide: BorderSide(color: palette.border),
  );
  return ThemeData(
    extensions: [palette],
    colorScheme: colors,
    fontFamily: 'Roboto',
    scaffoldBackgroundColor: palette.surface,
    textTheme: TextTheme(
      headlineSmall: title(23),
      titleLarge: title(18.5),
      titleMedium: title(15.5, 1.3),
      titleSmall: title(14, 1.3),
      bodyLarge: body(16),
      bodyMedium: body(15.5),
      bodySmall: body(13, palette.muted),
      labelLarge: menu,
    ),
    dividerTheme: DividerThemeData(color: palette.line, thickness: 1, space: 1),
    actionIconTheme: ActionIconThemeData(
      backButtonIconBuilder: (_) => const JkIcon(JkIcons.chevronLeft),
      closeButtonIconBuilder: (_) => const JkIcon(JkIcons.close),
    ),
    iconTheme: IconThemeData(color: palette.ink),
    appBarTheme: AppBarTheme(
      backgroundColor: palette.surface,
      surfaceTintColor: Colors.transparent,
      foregroundColor: palette.ink,
      scrolledUnderElevation: 0,
      centerTitle: true,
      titleTextStyle: title(20),
    ),
    filledButtonTheme: FilledButtonThemeData(
      style: FilledButton.styleFrom(
        // Le vert de la marque et le texte blanc servent dans les deux thèmes.
        backgroundColor: JobKibarColors.primary,
        foregroundColor: JobKibarColors.white,
        minimumSize: const Size(64, 54),
        shape: const StadiumBorder(),
        textStyle: button,
      ),
    ),
    outlinedButtonTheme: OutlinedButtonThemeData(
      style: OutlinedButton.styleFrom(
        minimumSize: const Size(64, 50),
        shape: const StadiumBorder(),
        side: BorderSide(color: palette.primary),
        textStyle: button,
      ),
    ),
    textButtonTheme: TextButtonThemeData(
      style: TextButton.styleFrom(textStyle: menu),
    ),
    menuButtonTheme: const MenuButtonThemeData(
      style: ButtonStyle(textStyle: WidgetStatePropertyAll(menu)),
    ),
    checkboxTheme: CheckboxThemeData(
      side: BorderSide(color: palette.ink, width: 1.8),
      shape: const RoundedRectangleBorder(
        borderRadius: BorderRadius.all(Radius.circular(5)),
      ),
    ),
    listTileTheme: ListTileThemeData(iconColor: palette.ink),
    snackBarTheme: SnackBarThemeData(
      behavior: SnackBarBehavior.floating,
      backgroundColor: dark ? palette.chip : palette.ink,
      contentTextStyle: const TextStyle(
        fontSize: 14,
        color: JobKibarColors.white,
      ),
    ),
    dialogTheme: DialogThemeData(
      backgroundColor: palette.raised,
      titleTextStyle: title(18),
    ),
    bottomSheetTheme: BottomSheetThemeData(
      backgroundColor: palette.raised,
      surfaceTintColor: Colors.transparent,
    ),
    switchTheme: SwitchThemeData(
      trackColor: WidgetStateProperty.resolveWith(
        (states) => states.contains(WidgetState.selected)
            ? JobKibarColors.primary
            : palette.border,
      ),
      thumbColor: const WidgetStatePropertyAll(Colors.white),
      trackOutlineColor: const WidgetStatePropertyAll(Colors.transparent),
    ),
    inputDecorationTheme: InputDecorationThemeData(
      filled: true,
      fillColor: palette.surface,
      border: field,
      enabledBorder: field,
    ),
  );
}
