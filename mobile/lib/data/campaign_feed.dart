import 'package:flutter/foundation.dart';

import 'account_controller.dart';
import 'api_client.dart';
import 'campaign.dart';

/// Publicités d'un emplacement. Tout échec est silencieux : il manque alors une publicité, jamais un avis.
class CampaignFeed extends ChangeNotifier {
  CampaignFeed(this._api, this._account, this._placement)
    : _signedIn = _account.signedIn {
    _account.addListener(_followAccount);
  }

  final ApiClient _api;
  final AccountController _account;
  final Placement _placement;

  List<Campaign> campaigns = const [];

  /// Vrai une fois la réponse du serveur connue : la régie extérieure n'occupe que les places qu'elle laisse libres.
  bool loaded = false;

  bool _networkAds = true;

  /// Vrai si la régie extérieure peut prendre les places libres.
  bool get networkOpen => loaded && _networkAds;

  bool _signedIn;
  Set<String>? _countries;
  int _request = 0;
  bool _disposed = false;

  /// Publicités de cette sélection déjà comptées comme vues.
  final Set<String> _seen = {};
  final Map<String, Future<Uint8List?>> _images = {};

  /// [countries] : pays consultés ; vide, tous.
  Future<void> load(Set<String> countries) async {
    _countries = countries;
    final request = ++_request;
    List<Campaign> next;
    var networkAds = _networkAds;
    try {
      final offer = await _account.campaigns(_placement, countries);
      next = offer.campaigns;
      networkAds = offer.networkAds;
    } on ApiException {
      // Sans réponse, la dernière consigne connue vaut toujours.
      next = const [];
    }
    if (request != _request || _disposed) return;
    _seen.clear();
    _show(next, loaded: true, networkAds: networkAds);
  }

  /// `null` si l'image n'a pas pu être chargée : le texte suffit.
  Future<Uint8List?> image(Campaign campaign, CampaignImage image) =>
      _images[image.id] ??= _loadImage(campaign.id, image.id);

  Future<Uint8List?> _loadImage(String campaignId, String imageId) async {
    try {
      return await _api.campaignImage(campaignId, imageId);
    } on ApiException {
      return null;
    }
  }

  void seen(Campaign campaign) {
    if (_seen.add(campaign.id)) _count(_api.countCampaignView(campaign.id));
  }

  void opened(Campaign campaign) =>
      _count(_api.countCampaignClick(campaign.id));

  Future<void> _count(Future<void> call) async {
    try {
      await call;
    } on ApiException {
      return;
    }
  }

  /// Une connexion ou une déconnexion change ce que la personne doit voir.
  void _followAccount() {
    if (_account.signedIn == _signedIn) return;
    _signedIn = _account.signedIn;
    final countries = _countries;
    if (countries == null) return;
    _show(const [], loaded: false, networkAds: _networkAds);
    load(countries);
  }

  void _show(
    List<Campaign> next, {
    required bool loaded,
    required bool networkAds,
  }) {
    if (campaigns.isEmpty &&
        next.isEmpty &&
        loaded == this.loaded &&
        networkAds == _networkAds) {
      return;
    }
    _networkAds = networkAds;
    campaigns = next;
    this.loaded = loaded;
    notifyListeners();
  }

  @override
  void dispose() {
    _disposed = true;
    _account.removeListener(_followAccount);
    super.dispose();
  }
}
