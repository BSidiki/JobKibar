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

const _firstCampaignAfter = 2;
const _campaignEvery = 12;

/// Place les publicités après le 2e avis, puis tous les 12 avis, chacune une seule fois. Une liste plus courte en montre
/// une à la fin ; une liste vide, aucune.
List<ListEntry> withCampaigns(
  List<NoticeSummary> notices,
  List<Campaign> campaigns,
) {
  final entries = <ListEntry>[];
  var used = 0;
  for (final (index, notice) in notices.indexed) {
    entries.add(NoticeEntry(notice));
    final shown = index + 1;
    final due =
        shown == _firstCampaignAfter + used * _campaignEvery ||
        (used == 0 && shown == notices.length);
    if (due && used < campaigns.length) {
      entries.add(CampaignEntry(campaigns[used++]));
    }
  }
  return entries;
}
