import 'package:flutter/widgets.dart';

/// Petit bâtiment d'une liste d'offres. Illustration générale : elle ne représente pas l'organisme, et sa forme ne
/// dépend que de l'identifiant de celui-ci, pour rester la même partout.
class BuildingIcon extends StatelessWidget {
  const BuildingIcon({super.key, required this.organizationId, this.size = 62});

  final String organizationId;
  final double size;

  @override
  Widget build(BuildContext context) => CustomPaint(
    size: Size.square(size),
    painter: _BuildingPainter(
      organizationId.codeUnits.fold(0, (sum, unit) => sum + unit) % 4,
    ),
  );
}

/// Repère de 48 × 48.
class _BuildingPainter extends CustomPainter {
  const _BuildingPainter(this.variant);

  /// Murs, contours et toits, vitres.
  static const _palettes = [
    (Color(0xFF8CC63F), Color(0xFF2F7D32), Color(0xFFDDF3C4)),
    (Color(0xFFF7DDC4), Color(0xFFE23B22), Color(0xFF1F7A5A)),
    (Color(0xFF7FB8A4), Color(0xFF22685A), Color(0xFFFFE08A)),
    (Color(0xFFF9B233), Color(0xFFB4610B), Color(0xFF22685A)),
  ];

  final int variant;

  @override
  void paint(Canvas canvas, Size size) {
    canvas.scale(size.width / 48, size.height / 48);
    final (wall, trim, glass) = _palettes[variant];
    void rect(double x, double y, double width, double height, Color color) =>
        canvas.drawRect(
          Rect.fromLTWH(x, y, width, height),
          Paint()..color = color,
        );
    void roof(double left, double top, double right, double bottom) =>
        canvas.drawPath(
          Path()
            ..moveTo(left, bottom)
            ..lineTo((left + right) / 2, top)
            ..lineTo(right, bottom)
            ..close(),
          Paint()..color = trim,
        );
    void window(double x, double y) {
      rect(x, y, 4, 6, trim);
      rect(x + .8, y + .8, 2.4, 4.4, glass);
    }

    if (variant == 1) {
      // Maison à fronton et colonnes.
      rect(5, 22, 38, 19, wall);
      roof(1, 8, 47, 23);
      rect(3, 22, 42, 3, trim);
      for (final x in [8.0, 15.0, 30.0, 37.0]) {
        rect(x, 25, 3, 15, trim);
      }
    } else {
      // Immeuble à corps central.
      rect(3, 17, 42, 24, wall);
      rect(2, 15, 44, 3, trim);
      rect(15, 9, 18, 32, wall);
      rect(13.5, 8, 21, 3, trim);
      if (variant == 3) {
        canvas.drawCircle(const Offset(24, 8), 5, Paint()..color = trim);
      } else {
        roof(16, 2, 32, 8.5);
      }
      for (final y in [21.0, 31.0]) {
        for (final x in [5.0, 10.0, 34.0, 39.0]) {
          window(x, y);
        }
      }
      for (final x in [17.0, 22.0, 27.0]) {
        window(x, 15);
      }
    }
    rect(20, 28, 8, 13, trim);
    rect(21.3, 29.5, 5.4, 11.5, glass);
    rect(1, 41, 46, 3, trim);
  }

  @override
  bool shouldRepaint(_BuildingPainter old) => old.variant != variant;
}
