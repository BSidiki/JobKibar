import 'package:flutter/foundation.dart';
import 'package:image/image.dart';

/// Taille acceptée par le serveur.
const maxProofSize = 900000;
const _maxSide = 1600;

/// Capture prête à envoyer : en JPEG, réduite, sans la position ni l'appareil enregistrés dans une photo. `null` si l'image est
/// illisible.
Future<Uint8List?> prepareProof(Uint8List content) =>
    compute(_prepare, content);

Uint8List? _prepare(Uint8List content) {
  final Image? decoded;
  try {
    decoded = decodeImage(content);
  } on Object {
    return null;
  }
  if (decoded == null) return null;
  var image = bakeOrientation(decoded);
  if (image.width > _maxSide || image.height > _maxSide) {
    image = image.width > image.height
        ? copyResize(image, width: _maxSide, interpolation: .linear)
        : copyResize(image, height: _maxSide, interpolation: .linear);
  }
  // Le JPEG n'a pas de transparence : fond blanc.
  final flat = Image(width: image.width, height: image.height)
    ..clear(ColorRgb8(255, 255, 255));
  compositeImage(flat, image);
  for (final quality in const [80, 50, 25]) {
    final jpeg = encodeJpg(flat, quality: quality);
    if (jpeg.length <= maxProofSize) return jpeg;
  }
  return null;
}
