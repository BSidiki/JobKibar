import 'package:flutter/widgets.dart';

import '../theme.dart';

/// Colline verte derrière la recherche de l'accueil.
class HillPainter extends CustomPainter {
  const HillPainter();

  /// Hauteur du sommet au-dessus du bas de la zone, sur les maquettes.
  static const _summit = 146.0;

  @override
  void paint(Canvas canvas, Size size) {
    final Size(:width, :height) = size;
    double y(double fromBottom) => height - fromBottom * _summit;
    canvas.drawPath(
      Path()
        ..moveTo(0, y(.55))
        ..cubicTo(width * .1, y(.82), width * .2, y(1), width * .31, y(1))
        ..cubicTo(width * .45, y(1), width * .52, y(.74), width * .66, y(.7))
        ..lineTo(width, y(.55))
        ..lineTo(width, height)
        ..lineTo(0, height)
        ..close(),
      Paint()..color = JobKibarColors.primary,
    );
  }

  @override
  bool shouldRepaint(HillPainter old) => false;
}

/// Formes vertes de la page de bienvenue, avec leur bord inférieur en vague. Repère de 332 × 310.
class WelcomeBlobPainter extends CustomPainter {
  const WelcomeBlobPainter();

  @override
  void paint(Canvas canvas, Size size) {
    canvas.scale(size.width / 332, size.height / 310);
    canvas.drawPath(
      Path()
        ..moveTo(0, 140)
        ..cubicTo(28, 128, 38, 108, 38, 78)
        ..cubicTo(38, 30, 70, 4, 112, 3)
        ..cubicTo(150, 2, 168, 18, 190, 38)
        ..cubicTo(225, 40, 250, 24, 275, 16)
        ..cubicTo(300, 9, 318, 10, 332, 14)
        ..lineTo(332, 300)
        ..lineTo(0, 310)
        ..close(),
      Paint()..color = JobKibarColors.primary,
    );
    canvas.drawPath(
      Path()
        ..moveTo(95, 310)
        ..cubicTo(80, 230, 90, 100, 175, 97)
        ..cubicTo(240, 95, 260, 150, 332, 130)
        ..lineTo(332, 310)
        ..close(),
      Paint()..color = const Color(0x1FFFFFFF),
    );
  }

  @override
  bool shouldRepaint(WelcomeBlobPainter old) => false;
}

/// Vague blanche qui coupe le bas de l'illustration de bienvenue. Repère de 332 × 40.
class WelcomeWavePainter extends CustomPainter {
  const WelcomeWavePainter();

  @override
  void paint(Canvas canvas, Size size) {
    canvas.scale(size.width / 332, size.height / 40);
    canvas.drawPath(
      Path()
        ..moveTo(0, 32)
        ..cubicTo(14, 14, 40, 4, 74, 7)
        ..cubicTo(130, 11, 190, 32, 260, 30)
        ..cubicTo(295, 29, 316, 24, 332, 20)
        ..lineTo(332, 41)
        ..lineTo(0, 41)
        ..close(),
      Paint()..color = JobKibarColors.white,
    );
  }

  @override
  bool shouldRepaint(WelcomeWavePainter old) => false;
}

/// Bandes rouge, or et verte de la page de démarrage. Repère de 330 × 150.
class WavesPainter extends CustomPainter {
  const WavesPainter();

  @override
  void paint(Canvas canvas, Size size) {
    canvas.scale(size.width / 330, size.height / 150);
    void wave(double left, double right, Color color) => canvas.drawPath(
      Path()
        ..moveTo(0, left)
        ..cubicTo(120, left + 4, 180, right + 24, 330, right)
        ..lineTo(330, 150)
        ..lineTo(0, 150)
        ..close(),
      Paint()..color = color,
    );
    wave(99, 1, JobKibarColors.red);
    wave(108, 31, JobKibarColors.gold);
    wave(118, 70, JobKibarColors.primary);
  }

  @override
  bool shouldRepaint(WavesPainter old) => false;
}
