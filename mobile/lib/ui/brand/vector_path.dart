import 'dart:ui';

/// Lit un tracé SVG réduit aux commandes absolues M, L, C, Q et Z.
Path parsePath(String data) {
  final path = Path();
  for (final match in RegExp('([MLCQZ])([^MLCQZ]*)').allMatches(data)) {
    final n = [
      for (final number in RegExp(r'-?\d*\.?\d+').allMatches(match[2]!))
        double.parse(number[0]!),
    ];
    switch (match[1]) {
      case 'M':
        path.moveTo(n[0], n[1]);
        // Les couples suivants sont des lignes, comme en SVG.
        for (var i = 2; i < n.length; i += 2) {
          path.lineTo(n[i], n[i + 1]);
        }
      case 'L':
        for (var i = 0; i < n.length; i += 2) {
          path.lineTo(n[i], n[i + 1]);
        }
      case 'C':
        for (var i = 0; i < n.length; i += 6) {
          path.cubicTo(n[i], n[i + 1], n[i + 2], n[i + 3], n[i + 4], n[i + 5]);
        }
      case 'Q':
        for (var i = 0; i < n.length; i += 4) {
          path.quadraticBezierTo(n[i], n[i + 1], n[i + 2], n[i + 3]);
        }
      case 'Z':
        path.close();
    }
  }
  return path;
}
