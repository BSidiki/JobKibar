import 'dart:async';

import 'package:flutter/foundation.dart';
import 'package:flutter/services.dart';
import 'package:flutter/widgets.dart';
import 'package:google_mobile_ads/google_mobile_ads.dart';

import 'data/network_ads.dart';

/// Identifiants du compte AdMob, donnés à la construction d'une version `release`. Le premier est aussi lu par
/// `android/app/build.gradle.kts`, pour le manifeste.
const _appId = String.fromEnvironment('JOBKIBAR_ADMOB_APP_ID');
const _unitId = String.fromEnvironment('JOBKIBAR_ADMOB_UNIT_ID');

/// Bloc de démonstration publié par Google : ses annonces de test ne rapportent rien et se touchent sans risque.
const demoUnitId = 'ca-app-pub-3940256099942544/2247696110';

/// Bloc d'annonces à utiliser, ou `null` sans publicité AdMob.
///
/// Une version d'essai n'affiche que des annonces de test, même si de vrais identifiants sont donnés : toucher ses propres
/// annonces peut faire fermer le compte AdMob. Une version de production n'affiche jamais d'annonce de test.
String? adUnitFor({
  required bool release,
  required String appId,
  required String unitId,
}) {
  if (!release) return demoUnitId;
  final valid =
      RegExp(r'^ca-app-pub-\d{16}~\d{10}$').hasMatch(appId) &&
      RegExp(r'^ca-app-pub-\d{16}/\d{10}$').hasMatch(unitId);
  return valid && unitId != demoUnitId ? unitId : null;
}

/// `null` hors d'Android, ou en production sans identifiants valables.
AdNetwork? configuredAdMob() {
  if (kIsWeb || defaultTargetPlatform != TargetPlatform.android) return null;
  final unit = adUnitFor(release: kReleaseMode, appId: _appId, unitId: _unitId);
  return unit == null ? null : AdMob(unit);
}

/// Annonces natives de Google AdMob, dessinées par `NativeAdLayout.kt`.
class AdMob implements AdNetwork {
  AdMob(this._unit);

  static const _factory = 'jobkibar';

  final String _unit;
  Future<void>? _start;

  bool get _demo => _unit == demoUnitId;

  @override
  Future<bool> prepare() async {
    try {
      await _gatherConsent();
      // Les annonces de test n'attendent pas la réponse de Google, liée au compte AdMob de l'éditeur.
      if (!_demo && !await ConsentInformation.instance.canRequestAds()) {
        return false;
      }
      await (_start ??= _initialize());
      return true;
    } on PlatformException catch (error) {
      debugPrint('AdMob indisponible : $error');
      return false;
    }
  }

  /// À chaque ouverture, comme Google le demande. Le formulaire n'apparaît que dans les pays où il est exigé, selon les
  /// messages publiés dans le compte AdMob. Après un échec, Google se fie au dernier choix connu.
  Future<void> _gatherConsent() {
    final done = Completer<void>();
    void finish(FormError? error) {
      if (error != null) debugPrint('Consentement : ${error.message}');
      if (!done.isCompleted) done.complete();
    }

    ConsentInformation.instance.requestConsentInfoUpdate(
      ConsentRequestParameters(),
      () => ConsentForm.loadAndShowConsentFormIfRequired(finish),
      finish,
    );
    return done.future;
  }

  Future<void> _initialize() async {
    await MobileAds.instance.updateRequestConfiguration(
      RequestConfiguration(maxAdContentRating: MaxAdContentRating.pg),
    );
    await MobileAds.instance.initialize();
  }

  @override
  Future<bool> privacyOptionsRequired() async {
    try {
      return await ConsentInformation.instance
              .getPrivacyOptionsRequirementStatus() ==
          PrivacyOptionsRequirementStatus.required;
    } on PlatformException {
      return false;
    }
  }

  @override
  Future<void> showPrivacyOptions() =>
      ConsentForm.showPrivacyOptionsForm((error) {
        if (error != null) debugPrint('Consentement : ${error.message}');
      });

  @override
  Future<NetworkAd?> load({
    required String badge,
    required String label,
  }) async {
    final loaded = Completer<NetworkAd?>();
    final ad = NativeAd(
      adUnitId: _unit,
      factoryId: _factory,
      request: const AdRequest(),
      // Le coin droit porte l'étiquette « Pub ».
      nativeAdOptions: NativeAdOptions(
        adChoicesPlacement: AdChoicesPlacement.topLeftCorner,
        videoOptions: VideoOptions(startMuted: true),
      ),
      customOptions: {'badge': badge, 'label': label},
      listener: NativeAdListener(
        onAdLoaded: (ad) => loaded.complete(_AdMobAd(ad as NativeAd)),
        onAdFailedToLoad: (ad, error) {
          debugPrint('Aucune annonce AdMob : $error');
          ad.dispose();
          loaded.complete(null);
        },
      ),
    );
    try {
      await ad.load();
    } on PlatformException catch (error) {
      debugPrint('Aucune annonce AdMob : $error');
      return null;
    }
    return loaded.future;
  }
}

class _AdMobAd implements NetworkAd {
  const _AdMobAd(this._ad);

  final NativeAd _ad;

  @override
  Widget get view => AdWidget(key: ObjectKey(_ad), ad: _ad);

  @override
  void dispose() => _ad.dispose();
}
