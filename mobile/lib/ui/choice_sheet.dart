import 'package:material_ui/material_ui.dart';

import '../l10n/app_localizations.dart';
import 'brand/icons.dart';
import 'theme.dart';

/// Liste où un seul choix est possible ; se ferme dès qu'il est fait. Renvoie `null` si rien n'a été touché.
Future<T?> chooseOne<T extends Object>(
  BuildContext context, {
  required String title,
  required List<(T, String)> choices,
  required T selected,
}) => _open(
  context,
  (context) => _Sheet(
    title: title,
    children: [
      for (final (value, label) in choices)
        ListTile(
          title: Text(label),
          selected: value == selected,
          trailing: value == selected
              ? const JkIcon(
                  JkIcons.check,
                  filled: true,
                  color: JobKibarColors.primary,
                )
              : null,
          onTap: () => Navigator.of(context).pop(value),
        ),
    ],
  ),
);

/// Liste où plusieurs choix sont possibles ; aucun choix signifie [any]. Renvoie `null` si elle est fermée sans valider.
Future<Set<T>?> chooseMany<T extends Object>(
  BuildContext context, {
  required String title,
  required String any,
  required List<(T, String)> choices,
  required Set<T> selected,
}) => _open(
  context,
  (_) =>
      _ManySheet(title: title, any: any, choices: choices, selected: selected),
);

Future<R?> _open<R>(BuildContext context, WidgetBuilder builder) =>
    showModalBottomSheet<R>(
      context: context,
      isScrollControlled: true,
      useSafeArea: true,
      showDragHandle: true,
      builder: builder,
    );

class _ManySheet<T extends Object> extends StatefulWidget {
  const _ManySheet({
    required this.title,
    required this.any,
    required this.choices,
    required this.selected,
  });

  final String title;
  final String any;
  final List<(T, String)> choices;
  final Set<T> selected;

  @override
  State<_ManySheet<T>> createState() => _ManySheetState<T>();
}

class _ManySheetState<T extends Object> extends State<_ManySheet<T>> {
  late final Set<T> _selected = {...widget.selected};

  @override
  Widget build(BuildContext context) => _Sheet(
    title: widget.title,
    action: FilledButton(
      onPressed: () => Navigator.of(context).pop(_selected),
      child: Text(AppLocalizations.of(context).validate),
    ),
    children: [
      CheckboxListTile(
        title: Text(widget.any),
        value: _selected.isEmpty,
        onChanged: (_) => setState(_selected.clear),
      ),
      for (final (value, label) in widget.choices)
        CheckboxListTile(
          title: Text(label),
          value: _selected.contains(value),
          onChanged: (checked) => setState(
            () => checked ?? false
                ? _selected.add(value)
                : _selected.remove(value),
          ),
        ),
    ],
  );
}

class _Sheet extends StatelessWidget {
  const _Sheet({required this.title, required this.children, this.action});

  final String title;
  final List<Widget> children;
  final Widget? action;

  @override
  Widget build(BuildContext context) => SafeArea(
    top: false,
    child: Column(
      mainAxisSize: MainAxisSize.min,
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        Padding(
          padding: const EdgeInsets.fromLTRB(20, 0, 20, 8),
          child: Semantics(
            header: true,
            child: Text(title, style: Theme.of(context).textTheme.titleLarge),
          ),
        ),
        Flexible(child: ListView(shrinkWrap: true, children: children)),
        if (action case final action?)
          Padding(
            padding: const EdgeInsets.fromLTRB(16, 8, 16, 16),
            child: action,
          ),
      ],
    ),
  );
}
