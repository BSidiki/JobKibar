import 'dart:math';

import 'package:flutter/widgets.dart';

import '../theme.dart';

/// Drapeau d'un pays de l'AES, rond dans les listes, rectangulaire dans une fiche. Purement décoratif : le nom ou le
/// code du pays l'accompagne toujours.
class CountryFlag extends StatelessWidget {
  const CountryFlag.round(this.code, {super.key, required double size})
    : width = size,
      height = size,
      _round = true;

  const CountryFlag(this.code, {super.key, this.width = 22, this.height = 16})
    : _round = false;

  final String code;
  final double width;
  final double height;
  final bool _round;

  @override
  Widget build(BuildContext context) {
    final flag = CustomPaint(
      size: Size(width, height),
      painter: _FlagPainter(code),
    );
    return _round
        ? ClipOval(child: flag)
        : ClipRRect(borderRadius: BorderRadius.circular(3), child: flag);
  }
}

class _FlagPainter extends CustomPainter {
  const _FlagPainter(this.code);

  static const _green = Color(0xFF0B9A45);
  static const _red = Color(0xFFEF1C24);
  static const _yellow = Color(0xFFFCD20F);
  static const _orange = Color(0xFFF7701D);

  final String code;

  @override
  void paint(Canvas canvas, Size size) {
    final Size(:width, :height) = size;
    void band(double left, double top, double right, double bottom, Color c) =>
        canvas.drawRect(
          Rect.fromLTRB(
            left * width,
            top * height,
            right * width,
            bottom * height,
          ),
          Paint()..color = c,
        );
    switch (code) {
      case 'BF':
        band(0, 0, 1, .5, _red);
        band(0, .5, 1, 1, _green);
        canvas.drawPath(_star(size), Paint()..color = _yellow);
      case 'ML':
        band(0, 0, 1 / 3, 1, _green);
        band(1 / 3, 0, 2 / 3, 1, _yellow);
        band(2 / 3, 0, 1, 1, _red);
      case 'NE':
        band(0, 0, 1, 1 / 3, _orange);
        band(0, 1 / 3, 1, 2 / 3, JobKibarColors.white);
        band(0, 2 / 3, 1, 1, _green);
        canvas.drawCircle(
          size.center(Offset.zero),
          height * .125,
          Paint()..color = _orange,
        );
      default:
        band(0, 0, 1, 1, JobKibarColors.chip);
    }
  }

  Path _star(Size size) {
    final center = size.center(Offset.zero);
    final outer = size.height * .2;
    return Path()..addPolygon([
      for (var point = 0; point < 10; point++)
        center +
            Offset.fromDirection(
              -pi / 2 + point * pi / 5,
              point.isEven ? outer : outer * .4,
            ),
    ], true);
  }

  @override
  bool shouldRepaint(_FlagPainter old) => old.code != code;
}
