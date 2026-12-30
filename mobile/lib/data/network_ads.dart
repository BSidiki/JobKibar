import 'dart:async';

import 'package:flutter/scheduler.dart';
import 'package:flutter/widgets.dart';

import 'account_controller.dart';

/// Annonce chargée, prête à s'afficher à un seul endroit à la fois.
abstract interface class NetworkAd {
  Widget get view;

  /// À appeler une fois [view] retirée de l'écran.
  void dispose();
}

/// Régie publicitaire extérieure (Google AdMob dans `admob.dart`).
abstract interface class AdNetwork {
  /// Recueille le consentement s'il est exigé, puis démarre la régie. Faux si aucune annonce ne peut être demandée.
  Future<bool> prepare();

  /// Vrai si la personne doit pouvoir revenir sur ses choix publicitaires.
  Future<bool> privacyOptionsRequired();

  Future<void> showPrivacyOptions();

  /// `null` sans annonce disponible. [badge] est l'étiquette « Pub », lue [label].
  Future<NetworkAd?> load({required String badge, required String label});
}

/// Autorise ou non les annonces de la régie. Elle n'est même pas démarrée pour un abonné Premium.
class NetworkAds extends ChangeNotifier {
  NetworkAds(this._network, this._account) {
    _account.addListener(_follow);
    _follow();
  }

  final AdNetwork? _network;
  final AccountController _account;

  bool _asked = false;
  bool _preparing = false;
  bool _ready = false;
  bool _open = false;
  bool _privacyOptions = false;
  bool _disposed = false;

  bool get open => _open;

  /// Vrai si les paramètres doivent proposer de revoir les choix publicitaires.
  bool get privacyOptions => _privacyOptions;

  /// Redemande l'accès à la régie, par exemple après une ouverture sans réseau.
  void retry() {
    if (!_ready && !_preparing) _asked = false;
    _follow();
  }

  Future<void> changePrivacy() async {
    final network = _network;
    if (network == null) return;
    await network.showPrivacyOptions();
    await _prepare(network);
  }

  void _follow() {
    final network = _network;
    if (network != null && !_asked && _account.adsAllowed) {
      _asked = true;
      _prepare(network);
    }
    _update(_privacyOptions);
  }

  Future<void> _prepare(AdNetwork network) async {
    _preparing = true;
    final ready = await network.prepare();
    final options = await network.privacyOptionsRequired();
    _preparing = false;
    if (_disposed) return;
    _ready = ready;
    _update(options);
  }

  void _update(bool options) {
    final open = _ready && _account.adsAllowed;
    if (open == _open && options == _privacyOptions) return;
    _open = open;
    _privacyOptions = options;
    notifyListeners();
  }

  @override
  void dispose() {
    _disposed = true;
    _account.removeListener(_follow);
    super.dispose();
  }
}

/// Au-delà, la régie demande de remplacer une annonce chargée.
const _lifetime = Duration(hours: 1);

class _Slot {
  _Slot(this.since);

  final DateTime since;
  NetworkAd? ad;
  bool failed = false;
}

/// Annonces d'une page, une par emplacement. Elles survivent au défilement, pour ne pas en redemander sans cesse.
class NetworkAdSlots extends ChangeNotifier {
  NetworkAdSlots(
    this._network,
    this._ads, {
    @visibleForTesting this.now = DateTime.now,
  }) {
    _ads.addListener(_follow);
  }

  final AdNetwork? _network;
  final NetworkAds _ads;
  final DateTime Function() now;
  final Map<int, _Slot> _slots = {};
  bool _disposed = false;

  /// Faux si l'emplacement doit disparaître : publicités exclues, ou aucune annonce disponible.
  bool isOpen(int slot) => _ads.open && !(_slots[slot]?.failed ?? false);

  /// `null` pendant le chargement.
  NetworkAd? ad(int slot) => _slots[slot]?.ad;

  /// Sans effet si l'annonce est déjà demandée.
  Future<void> load(
    int slot, {
    required String badge,
    required String label,
  }) async {
    final network = _network;
    if (network == null || !_ads.open || _slots.containsKey(slot)) return;
    final asked = _slots[slot] = _Slot(now());
    final ad = await network.load(badge: badge, label: label);
    if (_disposed || _slots[slot] != asked) {
      ad?.dispose();
      return;
    }
    asked
      ..ad = ad
      ..failed = ad == null;
    notifyListeners();
  }

  /// Redonne une chance aux emplacements vides et remplace les annonces trop anciennes. Les autres restent en place.
  void refresh() {
    _ads.retry();
    final oldest = now().subtract(_lifetime);
    _remove((slot) => slot.failed || slot.since.isBefore(oldest));
  }

  void _follow() {
    if (!_ads.open) _remove((_) => true);
    notifyListeners();
  }

  void _remove(bool Function(_Slot slot) test) {
    final removed = [
      for (final slot in _slots.values)
        if (test(slot)) slot,
    ];
    if (removed.isEmpty) return;
    _slots.removeWhere((_, slot) => removed.contains(slot));
    notifyListeners();
    // Les annonces quittent d'abord l'écran.
    SchedulerBinding.instance
      ..addPostFrameCallback((_) {
        for (final slot in removed) {
          slot.ad?.dispose();
        }
      })
      ..scheduleFrame();
  }

  @override
  void dispose() {
    _disposed = true;
    _ads.removeListener(_follow);
    for (final slot in _slots.values) {
      slot.ad?.dispose();
    }
    super.dispose();
  }
}
