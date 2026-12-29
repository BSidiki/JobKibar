import 'package:material_ui/material_ui.dart';

import 'theme.dart';

/// Pastille d'une rubrique : pleine et verte quand elle est choisie.
class TabPill extends StatelessWidget {
  const TabPill({
    super.key,
    required this.label,
    required this.selected,
    required this.onTap,
    this.padding = const EdgeInsets.symmetric(horizontal: 14, vertical: 12),
  });

  final String label;
  final bool selected;
  final VoidCallback onTap;
  final EdgeInsets padding;

  @override
  Widget build(BuildContext context) => Semantics(
    button: true,
    selected: selected,
    child: Material(
      color: selected ? JobKibarColors.primary : JobKibarColors.chip,
      borderRadius: BorderRadius.circular(20),
      child: InkWell(
        borderRadius: BorderRadius.circular(20),
        onTap: onTap,
        child: Padding(
          padding: padding,
          child: Text(
            label,
            textAlign: TextAlign.center,
            style: TextStyle(
              fontFamily: 'Poppins',
              fontWeight: FontWeight.w500,
              fontSize: 14.5,
              color: selected ? JobKibarColors.white : JobKibarColors.ink,
            ),
          ),
        ),
      ),
    ),
  );
}

/// Carte à bord fin des listes « Mes favoris » et « Notifications ».
class ListCard extends StatelessWidget {
  const ListCard({super.key, required this.child});

  final Widget child;

  @override
  Widget build(BuildContext context) => Padding(
    padding: const EdgeInsets.fromLTRB(12, 0, 12, 3),
    child: Material(
      color: JobKibarColors.white,
      clipBehavior: Clip.antiAlias,
      shape: RoundedRectangleBorder(
        borderRadius: BorderRadius.circular(14),
        side: const BorderSide(color: JobKibarColors.line, width: 1.3),
      ),
      child: child,
    ),
  );
}
