import 'package:flutter/widgets.dart';

import '../theme.dart';

/// Trait doré sous le slogan. Repère de 210 × 10.
class SwooshPainter extends CustomPainter {
  const SwooshPainter();

  @override
  void paint(Canvas canvas, Size size) {
    canvas.scale(size.width / 210, size.height / 10);
    canvas.drawPath(
      Path()
        ..moveTo(0, 10)
        ..cubicTo(60, -1, 150, -2, 210, 8)
        ..cubicTo(150, 2, 60, 3, 0, 10)
        ..close(),
      Paint()..color = JobKibarColors.gold,
    );
  }

  @override
  bool shouldRepaint(SwooshPainter old) => false;
}

/// Bandes de la marque au bas de la connexion, creusées au milieu. Repère de 427 × 68.
class ValleyPainter extends CustomPainter {
  const ValleyPainter();

  @override
  void paint(Canvas canvas, Size size) {
    canvas.scale(size.width / 427, size.height / 68);
    void wave(double left, double middle, double right, Color color) =>
        canvas.drawPath(
          Path()
            ..moveTo(0, left)
            ..cubicTo(60, middle, 130, middle + 5, 200, middle)
            ..cubicTo(280, middle - 8, 340, right, 427, right)
            ..lineTo(427, 68)
            ..lineTo(0, 68)
            ..close(),
          Paint()..color = color,
        );
    wave(18, 36, 0, JobKibarColors.red);
    wave(14, 36, 11, JobKibarColors.gold);
    wave(28, 48, 26, JobKibarColors.primary);
  }

  @override
  bool shouldRepaint(ValleyPainter old) => false;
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
