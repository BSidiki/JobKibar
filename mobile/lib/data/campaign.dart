import 'models.dart';

/// Endroit où une publicité s'affiche.
enum Placement {
  /// Entre les avis de la liste.
  list('LISTE'),

  /// Au bas de la fiche d'un avis.
  detail('FICHE');

  const Placement(this.code);

  final String code;
}

/// Image d'une publicité. Ses dimensions, connues d'avance, évitent que la page ne bouge au chargement.
class CampaignImage {
  CampaignImage.fromJson(Json json)
    : id = json['id'] as String,
      aspectRatio = (json['width'] as int) / (json['height'] as int);

  final String id;
  final double aspectRatio;
}

/// Publicité vendue par JobKibar. Toujours présentée comme telle, jamais comme un avis.
class Campaign {
  Campaign.fromJson(Json json)
    : id = json['id'] as String,
      advertiser = json['advertiserName'] as String,
      _titleFr = json['titleFr'] as String,
      _textFr = json['textFr'] as String,
      _titleEn = json['titleEn'] as String?,
      _textEn = json['textEn'] as String?,
      targetUrl = json['targetUrl'] as String?,
      image = switch (json['image']) {
        final Json image => CampaignImage.fromJson(image),
        _ => null,
      };

  final String id;
  final String advertiser;
  final String _titleFr;
  final String _textFr;
  final String? _titleEn;
  final String? _textEn;
  final String? targetUrl;
  final CampaignImage? image;

  /// Le français remplace un texte anglais que l'annonceur n'a pas fourni.
  String title(String language) =>
      language == 'en' ? _titleEn ?? _titleFr : _titleFr;

  String text(String language) =>
      language == 'en' ? _textEn ?? _textFr : _textFr;
}

/// Réponse du serveur pour un emplacement.
class CampaignOffer {
  CampaignOffer.fromJson(Json json)
    : campaigns = [
        for (final item in json['campaigns'] as List)
          Campaign.fromJson(item as Json),
      ],
      networkAds = json['networkAds'] as bool? ?? true;

  final List<Campaign> campaigns;

  /// Faux si la régie extérieure ne doit rien afficher ; absent d'un serveur plus ancien, qui ne l'interdit pas.
  final bool networkAds;
}

/// Élément de la liste des offres.
sealed class ListEntry {
  const ListEntry();
}

class NoticeEntry extends ListEntry {
  const NoticeEntry(this.notice);

  final NoticeSummary notice;
}

class CampaignEntry extends ListEntry {
  const CampaignEntry(this.campaign);

  final Campaign campaign;
}

/// Emplacement laissé à la régie extérieure.
class NetworkAdEntry extends ListEntry {
  const NetworkAdEntry(this.slot);

  final int slot;
}

const _firstCampaignAfter = 2;
const _campaignEvery = 12;

/// Place les publicités après le 2e avis, puis tous les 12 avis. Les campagnes de JobKibar passent d'abord, chacune une seule
/// fois ; la régie extérieure prend les places restantes que [networkOpen] accepte. Une liste plus courte montre une campagne à
/// la fin ; une liste vide, aucune publicité.
List<ListEntry> withAds(
  List<NoticeSummary> notices,
  List<Campaign> campaigns, {
  bool Function(int slot)? networkOpen,
}) {
  final entries = <ListEntry>[];
  var slot = 0;
  for (final (index, notice) in notices.indexed) {
    entries.add(NoticeEntry(notice));
    final shown = index + 1;
    if (shown == _firstCampaignAfter + slot * _campaignEvery) {
      if (slot < campaigns.length) {
        entries.add(CampaignEntry(campaigns[slot]));
      } else if (networkOpen?.call(slot) ?? false) {
        entries.add(NetworkAdEntry(slot));
      }
      slot++;
    }
  }
  if (slot == 0 && notices.isNotEmpty && campaigns.isNotEmpty) {
    entries.add(CampaignEntry(campaigns.first));
  }
  return entries;
}
