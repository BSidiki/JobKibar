import 'models.dart';

/// Formule en vente.
class PremiumPlan {
  PremiumPlan.fromJson(Json json)
    : id = json['id'] as String,
      nameFr = json['nameFr'] as String,
      nameEn = json['nameEn'] as String,
      durationDays = json['durationDays'] as int,
      price = (json['price'] as num).toInt();

  final String id;
  final String nameFr;
  final String nameEn;
  final int durationDays;

  /// Francs CFA.
  final int price;

  String name(String language) => language == 'en' ? nameEn : nameFr;
}

/// Opérateur à qui payer dans un pays.
class DepositOption {
  DepositOption.fromJson(Json json)
    : accountId = json['accountId'] as String,
      method = json['method'] as String,
      countryCode = json['countryCode'] as String,
      countryFr = json['countryFr'] as String,
      countryEn = json['countryEn'] as String;

  final String accountId;
  final String method;
  final String countryCode;
  final String countryFr;
  final String countryEn;

  String country(String language) => language == 'en' ? countryEn : countryFr;
}

/// Ce qui peut s'acheter maintenant.
class PremiumOffer {
  const PremiumOffer({required this.plans, required this.options});

  final List<PremiumPlan> plans;
  final List<DepositOption> options;

  bool get isOpen => plans.isNotEmpty && options.isNotEmpty;
}

enum PurchaseState {
  /// Commandé ; le paiement reste à faire et à prouver.
  toPay,
  waiting,
  refused,
  active,
  expired,
}

/// Demande d'abonnement payée par dépôt.
class Purchase {
  Purchase.fromJson(Json json)
    : this._(json, json['deposit'] as Json, json['status'] as String);

  Purchase._(Json json, Json deposit, String status)
    : reference = json['reference'] as String,
      planFr = json['planFr'] as String,
      planEn = json['planEn'] as String,
      amount = (json['amount'] as num).toInt(),
      method = json['method'] as String,
      startsAt = _date(json['startsAt']),
      endsAt = _date(json['endsAt']),
      state = switch ((deposit['status'], status)) {
        ('VALIDE', _) => PurchaseState.active,
        ('REFUSE', _) => PurchaseState.refused,
        ('A_VERIFIER', _) => PurchaseState.waiting,
        (_, 'EN_ATTENTE') => PurchaseState.toPay,
        _ => PurchaseState.expired,
      },
      accountNumber = deposit['accountNumber'] as String,
      accountHolder = deposit['accountHolder'] as String,
      ussdCode = deposit['ussdCode'] as String?,
      transactionId = deposit['transactionId'] as String?,
      refusalReason = deposit['refusalReason'] as String?;

  final String reference;
  final String planFr;
  final String planEn;

  /// Francs CFA.
  final int amount;
  final String method;
  final DateTime? startsAt;
  final DateTime? endsAt;
  final PurchaseState state;

  /// Numéro à créditer, et nom que l'opérateur doit afficher.
  final String accountNumber;
  final String accountHolder;

  /// Code à composer, montant compris ; `null` si l'opérateur n'en a pas, comme Wave.
  final String? ussdCode;
  final String? transactionId;
  final String? refusalReason;

  String plan(String language) => language == 'en' ? planEn : planFr;

  /// Demande à montrer en premier : celle qui attend JobKibar, sinon la dernière si elle attend la personne.
  static Purchase? ongoing(List<Purchase> newestFirst) =>
      newestFirst
          .where((purchase) => purchase.state == PurchaseState.waiting)
          .firstOrNull ??
      newestFirst
          .take(1)
          .where(
            (purchase) => const {
              PurchaseState.toPay,
              PurchaseState.refused,
            }.contains(purchase.state),
          )
          .firstOrNull;

  static DateTime? _date(Object? value) =>
      value is String ? DateTime.parse(value).toLocal() : null;
}

/// Nom d'un opérateur. Un opérateur ajouté plus tard au serveur garde son code.
String methodName(String method) => switch (method) {
  'ORANGE_MONEY' => 'Orange Money',
  'MOOV_MONEY' => 'Moov Money',
  'CORIS_MONEY' => 'Coris Money',
  'WAVE' => 'Wave',
  _ => method,
};
