import 'package:material_ui/material_ui.dart';

import '../data/account_controller.dart';
import '../l10n/app_localizations.dart';
import 'brand/decor.dart';
import 'brand/icons.dart';
import 'sign_in_page.dart';
import 'theme.dart';

/// Présentation montrée à la toute première ouverture.
class WelcomePage extends StatelessWidget {
  const WelcomePage({super.key, required this.account, required this.onDone});

  final AccountController account;
  final VoidCallback onDone;

  Future<void> _signIn(BuildContext context) async {
    if (await askToSignIn(context, account, registering: false)) onDone();
  }

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    final theme = Theme.of(context);
    return Scaffold(
      body: LayoutBuilder(
        builder: (context, constraints) => SingleChildScrollView(
          child: ConstrainedBox(
            constraints: BoxConstraints(minHeight: constraints.maxHeight),
            child: IntrinsicHeight(
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.stretch,
                children: [
                  _Illustration(
                    // Sur un petit écran, le texte et les boutons passent d'abord.
                    height: (constraints.maxHeight * .52).clamp(180, 460),
                  ),
                  Padding(
                    padding: const EdgeInsets.fromLTRB(44, 14, 30, 0),
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Semantics(
                          header: true,
                          child: Text(
                            l10n.welcomeTitle,
                            style: theme.textTheme.headlineSmall?.copyWith(
                              fontSize: 28,
                              height: 1.38,
                              color: JobKibarColors.inkGreen,
                            ),
                          ),
                        ),
                        const SizedBox(height: 18),
                        Text(
                          l10n.welcomeText,
                          style: theme.textTheme.bodyLarge?.copyWith(
                            fontSize: 17.5,
                            height: 1.55,
                          ),
                        ),
                      ],
                    ),
                  ),
                  const SizedBox(height: 28),
                  const _Dots(),
                  const Spacer(),
                  const SizedBox(height: 24),
                  Padding(
                    padding: const EdgeInsets.symmetric(horizontal: 22),
                    child: FilledButton(
                      onPressed: onDone,
                      child: Row(
                        mainAxisSize: MainAxisSize.min,
                        children: [
                          Flexible(child: Text(l10n.welcomeStart)),
                          const SizedBox(width: 12),
                          const JkIcon(JkIcons.arrowRight),
                        ],
                      ),
                    ),
                  ),
                  const SizedBox(height: 10),
                  Center(
                    child: TextButton(
                      onPressed: () => _signIn(context),
                      style: TextButton.styleFrom(
                        minimumSize: const Size(160, 48),
                        textStyle: const TextStyle(
                          fontFamily: 'Poppins',
                          fontWeight: FontWeight.w600,
                          fontSize: 16,
                        ),
                      ),
                      child: Text(l10n.signInAction),
                    ),
                  ),
                  SizedBox(height: 14 + MediaQuery.paddingOf(context).bottom),
                ],
              ),
            ),
          ),
        ),
      ),
    );
  }
}

class _Illustration extends StatelessWidget {
  const _Illustration({required this.height});

  final double height;

  @override
  Widget build(BuildContext context) {
    final top = MediaQuery.paddingOf(context).top;
    return SizedBox(
      height: height,
      child: ClipRect(
        child: Stack(
          fit: StackFit.expand,
          children: [
            Positioned(
              top: top + 38,
              left: 0,
              right: 0,
              bottom: 0,
              child: const CustomPaint(painter: WelcomeBlobPainter()),
            ),
            Positioned(
              top: top + 28,
              right: 0,
              bottom: 6,
              child: Image.asset(
                'assets/images/candidate.webp',
                fit: BoxFit.fitHeight,
                alignment: Alignment.bottomRight,
                excludeFromSemantics: true,
              ),
            ),
            const Positioned(
              left: 0,
              right: 0,
              bottom: -1,
              height: 47,
              child: CustomPaint(painter: WelcomeWavePainter()),
            ),
          ],
        ),
      ),
    );
  }
}

/// Les trois couleurs de la marque.
class _Dots extends StatelessWidget {
  const _Dots();

  @override
  Widget build(BuildContext context) => Row(
    mainAxisAlignment: MainAxisAlignment.center,
    children: [
      for (final color in const [
        JobKibarColors.primary,
        Color(0xFFE09A12),
        JobKibarColors.red,
      ])
        Container(
          width: 11,
          height: 11,
          margin: const EdgeInsets.symmetric(horizontal: 8),
          decoration: BoxDecoration(color: color, shape: BoxShape.circle),
        ),
    ],
  );
}
