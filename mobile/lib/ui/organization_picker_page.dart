import 'dart:async';

import 'package:material_ui/material_ui.dart';

import '../data/api_client.dart';
import '../data/models.dart';
import '../l10n/app_localizations.dart';
import 'brand/icons.dart';
import 'message_view.dart';

/// Choix d'un organisme par recherche sur le serveur : la liste peut devenir longue.
class OrganizationPickerPage extends StatefulWidget {
  const OrganizationPickerPage(this.api, {super.key});

  final ApiClient api;

  @override
  State<OrganizationPickerPage> createState() => _OrganizationPickerPageState();
}

class _OrganizationPickerPageState extends State<OrganizationPickerPage> {
  String _search = '';
  Timer? _delay;
  PageOf<Organization>? _result;
  ApiFailure? _failure;
  int _request = 0;

  @override
  void initState() {
    super.initState();
    _load();
  }

  @override
  void dispose() {
    _delay?.cancel();
    super.dispose();
  }

  void _onChanged(String text) {
    _search = text.trim();
    _delay?.cancel();
    _delay = Timer(const Duration(milliseconds: 400), _load);
  }

  Future<void> _load() async {
    final request = ++_request;
    setState(() {
      _result = null;
      _failure = null;
    });
    try {
      final result = await widget.api.organizations(_search);
      if (mounted && request == _request) setState(() => _result = result);
    } on ApiException catch (error) {
      if (mounted && request == _request) {
        setState(() => _failure = error.failure);
      }
    }
  }

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    return Scaffold(
      appBar: AppBar(title: Text(l10n.filterOrganization)),
      body: SafeArea(
        child: Column(
          children: [
            Padding(
              padding: const EdgeInsets.all(16),
              child: TextField(
                autofocus: true,
                maxLength: 100,
                onChanged: _onChanged,
                decoration: InputDecoration(
                  hintText: l10n.organizationSearch,
                  counterText: '',
                  prefixIcon: const Center(
                    widthFactor: 1,
                    heightFactor: 1,
                    child: JkIcon(JkIcons.search),
                  ),
                ),
              ),
            ),
            Expanded(child: _buildResult(l10n)),
          ],
        ),
      ),
    );
  }

  Widget _buildResult(AppLocalizations l10n) {
    if (_failure case final failure?) {
      return FailureView(failure: failure, onRetry: _load);
    }
    final result = _result;
    if (result == null) {
      return const Center(child: CircularProgressIndicator());
    }
    if (result.content.isEmpty) {
      return MessageView(icon: JkIcons.searchOff, text: l10n.organizationNone);
    }
    return ListView(
      children: [
        for (final organization in result.content)
          ListTile(
            title: Text(organization.label),
            onTap: () => Navigator.of(context).pop(organization),
          ),
        if (result.hasNext)
          Padding(
            padding: const EdgeInsets.all(16),
            child: Text(l10n.organizationMore, textAlign: TextAlign.center),
          ),
      ],
    );
  }
}
