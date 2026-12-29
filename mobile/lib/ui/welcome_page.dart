import 'package:material_ui/material_ui.dart';

import '../data/account_controller.dart';
import '../l10n/app_localizations.dart';
import 'brand/decor.dart';
import 'brand/icons.dart';
import 'sign_in_page.dart';
import 'theme.dart';

/// Présentation en trois pages, montrée à la toute première ouverture.
class WelcomePage extends StatefulWidget {
  const WelcomePage({super.key, required this.account, required this.onDone});

  final AccountController account;
  final VoidCallback onDone;

  @override
  State<WelcomePage> createState() => _WelcomePageState();
}

class _WelcomePageState extends State<WelcomePage> {
  static const _count = 3;

  final _pages = PageController();
  int _page = 0;

  @override
  void dispose() {
    _pages.dispose();
    super.dispose();
  }

  void _show(int page) => _pages.animateToPage(
    page,
    duration: const Duration(milliseconds: 300),
    curve: Curves.easeOut,
  );

  /// Page de connexion, où l'on peut aussi continuer sans compte. Un simple retour ramène à la présentation.
  Future<void> _enter() async {
    final chosen = await openSignIn(
      context,
      widget.account,
      registering: false,
    );
    if (chosen != null) widget.onDone();
  }

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    void next() => _show(_page + 1);
    return PopScope(
      canPop: _page == 0,
      onPopInvokedWithResult: (popped, _) {
        if (!popped) _show(_page - 1);
      },
      child: Scaffold(
        body: PageView(
          controller: _pages,
          onPageChanged: (page) => setState(() => _page = page),
          children: [
            _PresentationPage(
              image: 'assets/images/onboarding-search.webp',
              title: l10n.onboardingSearchTitle,
              text: l10n.onboardingSearchText,
              dots: const _Dots(page: 0, count: _count),
              onNext: next,
              onSkip: _enter,
            ),
            _PresentationPage(
              image: 'assets/images/onboarding-alerts.webp',
              title: l10n.onboardingAlertsTitle,
              text: l10n.onboardingAlertsText,
              dots: const _Dots(page: 1, count: _count),
              onNext: next,
              onSkip: _enter,
            ),
            _PresentationPage(
              image: 'assets/images/onboarding-notices.webp',
              title: l10n.onboardingNoticesTitle,
              text: l10n.onboardingNoticesText,
              dots: const _Dots(page: 2, count: _count),
              onNext: _enter,
              onSkip: _enter,
              last: true,
            ),
          ],
        ),
      ),
    );
  }
}

/// Illustration, titre, texte et bouton « Suivant », ou « Commencer » et les vagues sur la dernière page.
class _PresentationPage extends StatelessWidget {
  const _PresentationPage({
    required this.image,
    required this.title,
    required this.text,
    required this.dots,
    required this.onNext,
    required this.onSkip,
    this.last = false,
  });

  final String image;
  final String title;
  final String text;
  final Widget dots;
  final VoidCallback onNext;
  final VoidCallback onSkip;
  final bool last;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    final theme = Theme.of(context);
    return SafeArea(
      bottom: !last,
      child: LayoutBuilder(
        builder: (context, constraints) => SingleChildScrollView(
          child: ConstrainedBox(
            constraints: BoxConstraints(minHeight: constraints.maxHeight),
            child: IntrinsicHeight(
              child: Column(
                children: [
                  Align(
                    alignment: AlignmentDirectional.centerEnd,
                    child: TextButton(
                      onPressed: onSkip,
                      style: TextButton.styleFrom(
                        minimumSize: const Size(80, 48),
                        textStyle: const TextStyle(
                          fontFamily: 'Poppins',
                          fontWeight: FontWeight.w600,
                          fontSize: 17,
                        ),
                      ),
                      child: Text(l10n.onboardingSkip),
                    ),
                  ),
                  Padding(
                    padding: EdgeInsets.symmetric(horizontal: last ? 4 : 30),
                    child: Image.asset(
                      image,
                      // Sur un petit écran, le texte et le bouton passent d'abord.
                      height: (constraints.maxHeight * .46).clamp(140, 380),
                      excludeFromSemantics: true,
                    ),
                  ),
                  const SizedBox(height: 26),
                  Padding(
                    padding: const EdgeInsets.symmetric(horizontal: 22),
                    child: Column(
                      children: [
                        Semantics(
                          header: true,
                          child: ConstrainedBox(
                            constraints: BoxConstraints(
                              maxWidth: last ? 310 : double.infinity,
                            ),
                            child: Text(
                              title,
                              textAlign: TextAlign.center,
                              style: theme.textTheme.headlineSmall?.copyWith(
                                fontSize: last ? 29 : 25,
                              ),
                            ),
                          ),
                        ),
                        const SizedBox(height: 14),
                        ConstrainedBox(
                          constraints: const BoxConstraints(maxWidth: 266),
                          child: Text(
                            text,
                            textAlign: TextAlign.center,
                            style: theme.textTheme.bodyLarge?.copyWith(
                              fontSize: 18,
                              height: 1.6,
                              color: JobKibarColors.text,
                            ),
                          ),
                        ),
                      ],
                    ),
                  ),
                  const SizedBox(height: 24),
                  const Spacer(),
                  dots,
                  const SizedBox(height: 28),
                  Padding(
                    padding: const EdgeInsets.fromLTRB(22, 0, 22, 22),
                    child: SizedBox(
                      width: double.infinity,
                      child: FilledButton(
                        onPressed: onNext,
                        child: Row(
                          mainAxisSize: MainAxisSize.min,
                          children: [
                            Flexible(
                              child: Text(
                                last ? l10n.welcomeStart : l10n.onboardingNext,
                              ),
                            ),
                            if (last) ...[
                              const SizedBox(width: 14),
                              const JkIcon(JkIcons.arrowRight),
                            ],
                          ],
                        ),
                      ),
                    ),
                  ),
                  if (last)
                    SizedBox(
                      width: double.infinity,
                      height: constraints.maxWidth * .16,
                      child: const CustomPaint(painter: ValleyPainter()),
                    ),
                ],
              ),
            ),
          ),
        ),
      ),
    );
  }
}

/// Un point par page ; celui de la page montrée est vert.
class _Dots extends StatelessWidget {
  const _Dots({required this.page, required this.count});

  final int page;
  final int count;

  @override
  Widget build(BuildContext context) => Semantics(
    label: AppLocalizations.of(context).onboardingPage(page + 1, count),
    child: Row(
      mainAxisSize: MainAxisSize.min,
      children: [
        for (var index = 0; index < count; index++)
          Container(
            width: 11,
            height: 11,
            margin: const EdgeInsets.symmetric(horizontal: 9),
            decoration: BoxDecoration(
              color: index == page
                  ? JobKibarColors.primary
                  : JobKibarColors.border,
              shape: BoxShape.circle,
            ),
          ),
      ],
    ),
  );
}
