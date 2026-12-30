import 'package:material_ui/material_ui.dart';

import '../theme.dart';
import 'vector_path.dart';

// Tracés relevés sur la planche d'identité visuelle, dans un même repère de 1060 × 820.
final _people = parsePath(
  'M348 518C319 515 297 510 296 506C294 502 296 466 299 446C311 361 372 300 428 315C431 316 439 318 446 319C463 321 463 321 455 334C439 361 439 407 454 436C467 459 497 476 526 477C543 478 541 482 516 492C468 513 400 523 348 518ZM749 487C738 484 736 483 709 453C687 430 677 418 670 409C666 403 667 403 656 413C630 439 590 457 556 459C540 460 522 456 506 448C450 421 462 326 527 293C539 287 540 287 551 292C571 301 575 302 592 302C611 302 620 300 643 290C656 284 658 284 669 289C699 301 721 339 719 373C718 380 718 380 725 386C746 405 784 446 786 451C793 471 771 492 749 487ZM433 304C375 298 367 227 422 212C442 207 464 214 474 228C499 263 474 308 433 304ZM576 277C528 264 510 203 542 166C584 120 662 147 665 208C667 254 622 289 576 277Z',
);
final _crescent = parsePath(
  'M402 583C369 578 333 565 307 548C291 537 292 534 310 539C397 561 508 540 603 483C622 472 640 460 650 452C662 442 666 440 666 444C666 446 651 468 640 483C589 550 481 596 402 583ZM248 503C225 475 216 461 207 436C147 268 267 81 458 43C584 18 706 62 757 150C763 161 762 160 784 157C809 154 810 155 793 170C779 183 779 182 785 197C792 216 789 218 770 202C762 196 760 195 757 197C752 200 740 207 737 209C730 212 729 208 734 199C742 186 741 183 727 176C713 169 715 165 734 163C751 161 752 158 739 147C686 103 598 86 512 102C461 112 431 125 384 155C304 208 253 287 240 379C238 392 238 434 240 447C244 472 251 500 254 502C255 502 255 503 255 505C255 508 252 508 248 503Z',
);
final _job = parsePath(
  'M120 612L160 612L160 732C160 768 138 785 106 785C88 785 73 779 65 770C58 761 63 745 75 741C82 739 87 746 98 746C113 746 120 738 120 722ZM236 653C273 653 298 679 298 719C298 759 273 785 236 785C199 785 174 759 174 719C174 679 199 653 236 653ZM236 686C221 686 212 699 212 719C212 739 221 752 236 752C251 752 260 739 260 719C260 699 251 686 236 686ZM310 605L347 605L347 782L310 782ZM373 653C410 653 435 679 435 719C435 759 410 785 373 785C336 785 311 759 311 719C311 679 336 653 373 653ZM372 686C357 686 346 699 346 719C346 739 357 752 372 752C388 752 398 739 398 719C398 699 388 686 372 686Z',
);
final _kibar = parsePath(
  'M449 612L488 612L488 676L538 612L586 612L531 690L592 782L547 782L503 716L488 734L488 782L449 782ZM598 654L637 654L637 782L598 782ZM618 600C630 600 640 609 640 621C640 633 630 642 618 642C606 642 596 633 596 621C596 609 606 600 618 600ZM656 600L696 600L696 782L656 782ZM721 653C759 653 785 679 785 719C785 759 759 785 721 785C683 785 657 759 657 719C657 679 683 653 721 653ZM721 686C705 686 695 699 695 719C695 739 705 752 721 752C737 752 747 739 747 719C747 699 737 686 721 686ZM803 696C798 690 796 680 802 672C812 658 832 652 853 652C892 652 911 671 911 706L911 782L875 782L875 769C865 780 851 786 835 786C808 786 791 770 791 746C791 716 815 703 848 703L871 703C871 690 865 683 849 683C836 683 826 687 816 693C811 696 806 699 803 696ZM871 725L852 725C837 725 830 731 830 741C830 751 836 757 847 757C861 757 871 747 871 733ZM930 654L966 654L966 674C976 659 990 652 1008 652C1016 652 1018 655 1018 662L1016 683C1015 690 1012 690 1004 689C982 687 969 700 969 722L969 782L930 782Z',
);

const _symbol = Rect.fromLTRB(191, 36, 803, 584);
const _word = Rect.fromLTRB(60, 598, 1019, 787);
const _whole = Rect.fromLTRB(60, 36, 1019, 787);

/// Logo : symbole et nom.
class JobKibarLogo extends StatelessWidget {
  const JobKibarLogo({super.key, required this.width})
    : _bounds = _whole,
      _onDark = false;

  /// Nom seul, pour la barre du haut.
  const JobKibarLogo.wordmark({super.key, required this.width})
    : _bounds = _word,
      _onDark = false;

  /// Symbole seul, blanc et or, pour un fond vert.
  const JobKibarLogo.symbolOnDark({super.key, required this.width})
    : _bounds = _symbol,
      _onDark = true;

  final double width;
  final Rect _bounds;
  final bool _onDark;

  @override
  Widget build(BuildContext context) => Semantics(
    label: 'JobKibar',
    image: true,
    child: CustomPaint(
      size: Size(width, width * _bounds.height / _bounds.width),
      painter: _LogoPainter(
        _bounds,
        _onDark || Theme.of(context).brightness == Brightness.dark,
      ),
    ),
  );
}

class _LogoPainter extends CustomPainter {
  const _LogoPainter(this.bounds, this.onDark);

  final Rect bounds;
  final bool onDark;

  @override
  void paint(Canvas canvas, Size size) {
    canvas
      ..scale(size.width / bounds.width)
      ..translate(-bounds.left, -bounds.top);
    void draw(Path path, Color color) =>
        canvas.drawPath(path, Paint()..color = color);
    if (bounds != _word) {
      draw(_people, onDark ? JobKibarColors.white : JobKibarColors.primary);
      draw(_crescent, JobKibarColors.gold);
    }
    if (bounds != _symbol) {
      // Sur fond sombre, les couleurs de l'icône de l'application : blanc et or.
      draw(_job, onDark ? JobKibarColors.white : JobKibarColors.primaryDark);
      draw(_kibar, onDark ? JobKibarColors.gold : JobKibarColors.red);
    }
  }

  @override
  bool shouldRepaint(_LogoPainter old) =>
      old.bounds != bounds || old.onDark != onDark;
}
