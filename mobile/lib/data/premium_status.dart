import 'models.dart';

/// Abonnement du candidat, tel que le serveur le décide.
class PremiumStatus {
  const PremiumStatus({this.until, required this.onSale});

  PremiumStatus.fromJson(Json json)
    : until = switch (json['until']) {
        final String value => DateTime.parse(value).toLocal(),
        _ => null,
      },
      onSale = json['onSale'] as bool;

  /// Fin de l'abonnement en cours, ou `null` sans abonnement.
  final DateTime? until;

  /// Vrai si Premium peut être acheté sur le site.
  final bool onSale;
}
