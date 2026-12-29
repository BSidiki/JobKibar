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
    color: JobKibarColors.ivory,
    child: LayoutBuilder(
      builder: (context, constraints) {
        final width = constraints.maxWidth;
        final sceneWidth = width.clamp(0.0, constraints.maxHeight * .62);
        return Stack(
          alignment: Alignment.bottomCenter,
          children: [
            Positioned(
              bottom: sceneWidth * .14,
              width: width,
              height: sceneWidth * 1124 / 1298,
              // Le ciel de l'illustration se fond dans la page.
              child: ShaderMask(
                shaderCallback: const LinearGradient(
                  begin: Alignment.topCenter,
                  end: Alignment(0, -.6),
                  colors: [Colors.transparent, Colors.black],
                ).createShader,
                blendMode: BlendMode.dstIn,
                child: Image.asset(
                  'assets/images/sahel.webp',
                  fit: BoxFit.cover,
                  alignment: Alignment.bottomCenter,
                  excludeFromSemantics: true,
                ),
              ),
            ),
            Positioned(
              bottom: 0,
              width: width,
              height: sceneWidth * 150 / 330,
              child: const CustomPaint(painter: WavesPainter()),
            ),
            Positioned(
              top: constraints.maxHeight * .15,
              width: sceneWidth * .86,
              child: Column(
                children: [
                  JobKibarLogo(width: sceneWidth * .72),
                  SizedBox(height: sceneWidth * .045),
                  MediaQuery.withClampedTextScaling(
                    maxScaleFactor: 1.2,
                    child: Text(
                      AppLocalizations.of(context).tagline,
                      textAlign: TextAlign.center,
                      style: TextStyle(
                        fontSize: sceneWidth * .056,
                        height: 1.5,
                        fontWeight: FontWeight.w600,
                        color: JobKibarColors.ink,
                      ),
                    ),
                  ),
                ],
              ),
            ),
          ],
        );
      },
    ),
  );
}
