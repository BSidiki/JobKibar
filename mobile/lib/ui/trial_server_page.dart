import 'package:material_ui/material_ui.dart';

import '../data/api_client.dart';
import '../l10n/app_localizations.dart';
import '../trial_server.dart';
import 'theme.dart';

/// Change l'adresse de l'API dans une version d'essai, après avoir vérifié qu'elle répond.
class TrialServerPage extends StatefulWidget {
  const TrialServerPage({
    super.key,
    required this.api,
    required this.onChanged,
  });

  final ApiClient api;

  /// Enregistre l'adresse et redémarre l'application dessus.
  final ValueChanged<Uri> onChanged;

  @override
  State<TrialServerPage> createState() => _TrialServerPageState();
}

class _TrialServerPageState extends State<TrialServerPage> {
  late final _address = TextEditingController(text: '${widget.api.baseUrl}');
  bool _checking = false;
  String? _error;

  @override
  void dispose() {
    _address.dispose();
    super.dispose();
  }

  Future<void> _submit() async {
    if (_checking) return;
    final l10n = AppLocalizations.of(context);
    final address = parseTrialAddress(_address.text);
    if (address == null) {
      setState(() => _error = l10n.trialServerInvalid);
      return;
    }
    setState(() {
      _checking = true;
      _error = null;
    });
    final answers = await widget.api.answersAt(address);
    if (!mounted) return;
    if (answers) {
      widget.onChanged(address);
      return;
    }
    setState(() {
      _checking = false;
      _error = l10n.trialServerSilent('$address');
    });
  }

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    return Scaffold(
      appBar: AppBar(title: Text(l10n.trialServer)),
      body: SafeArea(
        child: ListView(
          padding: const EdgeInsets.all(20),
          children: [
            Text(l10n.trialServerInfo),
            const SizedBox(height: 20),
            TextField(
              controller: _address,
              keyboardType: TextInputType.url,
              autocorrect: false,
              onSubmitted: (_) => _submit(),
              decoration: InputDecoration(
                labelText: l10n.trialServerAddress,
                hintText: '192.168.1.20:18080',
                errorText: _error,
                errorMaxLines: 6,
              ),
            ),
            const SizedBox(height: 20),
            FilledButton(
              onPressed: _checking ? null : _submit,
              child: _checking
                  ? const SizedBox.square(
                      dimension: 22,
                      child: CircularProgressIndicator(
                        strokeWidth: 2.5,
                        color: JobKibarColors.primary,
                      ),
                    )
                  : Text(l10n.trialServerSave, textAlign: TextAlign.center),
            ),
          ],
        ),
      ),
    );
  }
}
