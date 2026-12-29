import 'package:material_ui/material_ui.dart';

import '../l10n/app_localizations.dart';
import 'brand/decor.dart';
import 'brand/logo.dart';
import 'theme.dart';

/// Page de démarrage, montrée un court instant pendant le premier chargement.
class SplashPage extends StatelessWidget {
  const SplashPage({super.key});

  @override
  Widget build(BuildContext context) => Material(
    color: JobKibarColors.white,
    child: LayoutBuilder(
      builder: (context, constraints) {
        final width = constraints.maxWidth;
        final height = constraints.maxHeight;
        final sceneWidth = width.clamp(0.0, height * .62);
        return Stack(
          alignment: Alignment.topCenter,
          children: [
            Positioned(
              bottom: 0,
              width: width,
              height: sceneWidth * .27,
              child: const CustomPaint(painter: WavesPainter()),
            ),
            Positioned(
              top: height * .235,
              width: sceneWidth * .86,
              child: Column(
                children: [
                  JobKibarLogo(width: sceneWidth * .69),
                  SizedBox(height: sceneWidth * .045),
                  MediaQuery.withClampedTextScaling(
                    maxScaleFactor: 1.2,
                    child: Text(
                      AppLocalizations.of(context).tagline,
                      textAlign: TextAlign.center,
                      style: TextStyle(
                        fontSize: sceneWidth * .058,
                        height: 1.5,
                        fontWeight: FontWeight.w600,
                        color: JobKibarColors.ink,
                      ),
                    ),
                  ),
                ],
              ),
            ),
            Positioned(top: height * .775, child: const _Dashes()),
          ],
        );
      },
    ),
  );
}

/// Trois tirets, du plus long au plus court : l'application se prépare.
class _Dashes extends StatelessWidget {
  const _Dashes();

  @override
  Widget build(BuildContext context) => Row(
    children: [
      for (final (width, color) in const [
        (58.0, JobKibarColors.primary),
        (25.0, Color(0xFF9FD3B4)),
        (15.0, Color(0xFFB9E0C9)),
      ])
        Container(
          width: width,
          height: 8,
          margin: const EdgeInsets.symmetric(horizontal: 3),
          decoration: BoxDecoration(
            color: color,
            borderRadius: BorderRadius.circular(4),
          ),
        ),
    ],
  );
}
