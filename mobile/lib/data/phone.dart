/// Indicatifs des pays de l'AES. Leurs numéros nationaux ont huit chiffres.
const dialCodes = {'BF': '+226', 'ML': '+223', 'NE': '+227'};

/// Numéro international sans espace, vide si rien n'est saisi, ou `null` s'il est incorrect. Un numéro saisi avec son
/// propre indicatif, `+` ou `00`, est accepté pour tous les pays.
String? internationalPhone(String country, String typed) {
  final text = typed
      .replaceAll(RegExp(r'[\s.\-()]'), '')
      .replaceFirst(RegExp('^00'), '+');
  if (text.isEmpty) return '';
  if (text.startsWith('+')) {
    final national = RegExp(r'^\+22[367](?=\d)').hasMatch(text);
    final valid = national ? r'^\+22[367]\d{8}$' : r'^\+[1-9]\d{7,14}$';
    return RegExp(valid).hasMatch(text) ? text : null;
  }
  return RegExp(r'^\d{8}$').hasMatch(text)
      ? '${dialCodes[country]}$text'
      : null;
}

/// Adresse e-mail ou numéro international saisi pour se connecter, ou `null`. Sans indicatif, un numéro est du Burkina
/// Faso.
String? signInIdentifier(String typed) {
  final text = typed.trim();
  if (isEmailAddress(text)) return text;
  final phone = internationalPhone('BF', text);
  return phone == null || phone.isEmpty ? null : phone;
}

bool isEmailAddress(String text) =>
    RegExp(r'^[^@\s]+@[^@\s]+\.[^@\s]+$').hasMatch(text);

/// Pays et numéro à montrer dans un champ de saisie : `+22670123456` devient `('BF', '70 12 34 56')`.
(String, String) splitPhone(String? stored) {
  if (stored == null) return ('BF', '');
  for (final MapEntry(key: country, value: code) in dialCodes.entries) {
    if (stored.startsWith(code)) {
      return (
        country,
        stored
            .substring(code.length)
            .replaceAllMapped(RegExp(r'\d{2}(?=\d)'), (pair) => '${pair[0]} '),
      );
    }
  }
  return ('BF', stored);
}

/// Numéro à lire : `+22670123456` devient `+226 70 12 34 56`.
String displayPhone(String stored) {
  final (country, number) = splitPhone(stored);
  return number.startsWith('+') ? number : '${dialCodes[country]} $number';
}

/// Prénoms à utiliser pour saluer. L'usage est d'écrire le nom de famille en capitales ; sans cet indice, rien ne dit
/// lequel des mots est le nom, et tout est gardé.
String greetingNameOf(String fullName) {
  final given = fullName
      .split(RegExp(r'\s+'))
      .where((word) => word != word.toUpperCase());
  return given.isEmpty ? fullName : given.join(' ');
}
