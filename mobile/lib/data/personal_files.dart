import 'dart:convert';
import 'dart:io';

import 'package:file_selector/file_selector.dart';
import 'package:flutter/foundation.dart';
import 'package:image_picker/image_picker.dart';
import 'package:path_provider/path_provider.dart';
import 'package:share_plus/share_plus.dart';

typedef PersonalFile = ({String name, Uint8List content});

/// Taille maximale d'un CV.
const maxResumeSize = 10 * 1024 * 1024;

/// Accès du téléphone aux fichiers de la personne. Rien n'en sort sans un partage qu'elle demande elle-même.
abstract interface class DeviceFiles {
  Future<Uint8List?> read(String owner, String name);

  /// `null` efface le fichier.
  Future<void> write(String owner, String name, Uint8List? content);

  /// Efface tous les fichiers de ce compte.
  Future<void> clear(String owner);

  /// `null` si la personne renonce.
  Future<Uint8List?> pickPhoto();

  /// Capture d'un paiement ; `null` si la personne renonce.
  Future<Uint8List?> pickProof();

  /// `null` si la personne renonce. Le contenu n'est lu que si le fichier ne dépasse pas [maxResumeSize].
  Future<PersonalFile?> pickPdf();

  Future<void> sharePdf(PersonalFile file);
}

/// Dossier privé de l'application, que ni les autres applications ni les sauvegardes d'Android ne lisent.
class PrivateDeviceFiles implements DeviceFiles {
  static Future<Directory> _folder(String owner) async {
    final root = await getApplicationSupportDirectory();
    // Une adresse longue dépasserait la taille permise d'un nom.
    final name = base64Url
        .encode(utf8.encode(owner))
        .replaceAllMapped(RegExp('.{200}'), (part) => '${part[0]}/');
    return Directory('${root.path}/personal/$name');
  }

  @override
  Future<Uint8List?> read(String owner, String name) async {
    final file = File('${(await _folder(owner)).path}/$name');
    return await file.exists() ? file.readAsBytes() : null;
  }

  @override
  Future<void> write(String owner, String name, Uint8List? content) async {
    final file = File('${(await _folder(owner)).path}/$name');
    if (content != null) {
      await file.parent.create(recursive: true);
      await file.writeAsBytes(content, flush: true);
    } else if (await file.exists()) {
      await file.delete();
    }
  }

  @override
  Future<void> clear(String owner) async {
    final folder = await _folder(owner);
    if (await folder.exists()) await folder.delete(recursive: true);
  }

  /// Réduite pour un petit rond : la photo d'origine n'est pas copiée.
  @override
  Future<Uint8List?> pickPhoto() async => (await ImagePicker().pickImage(
    source: ImageSource.gallery,
    maxWidth: 512,
    maxHeight: 512,
    imageQuality: 85,
    requestFullMetadata: false,
  ))?.readAsBytes();

  @override
  Future<Uint8List?> pickProof() async => (await ImagePicker().pickImage(
    source: ImageSource.gallery,
    maxWidth: 1600,
    maxHeight: 1600,
    requestFullMetadata: false,
  ))?.readAsBytes();

  @override
  Future<PersonalFile?> pickPdf() async {
    final file = await openFile(
      acceptedTypeGroups: const [
        XTypeGroup(extensions: ['pdf'], mimeTypes: ['application/pdf']),
      ],
    );
    if (file == null) return null;
    if (await file.length() > maxResumeSize) throw const ResumeRefused();
    return (name: file.name, content: await file.readAsBytes());
  }

  @override
  Future<void> sharePdf(PersonalFile file) => SharePlus.instance.share(
    ShareParams(
      files: [XFile.fromData(file.content, mimeType: 'application/pdf')],
      fileNameOverrides: [file.name],
    ),
  );
}

/// Fichier trop lourd, ou qui n'est pas un PDF.
class ResumeRefused implements Exception {
  const ResumeRefused();
}

/// Photo et CV du compte ouvert, gardés sur ce téléphone seulement. Un autre compte ne les voit pas.
class PersonalFiles extends ChangeNotifier {
  PersonalFiles(this._device);

  static const _photo = 'photo';
  static const _resume = 'cv.pdf';
  static const _resumeName = 'cv-nom';

  final DeviceFiles _device;
  String? _owner;
  Uint8List? _photoContent;
  PersonalFile? _resumeFile;
  bool _disposed = false;

  Uint8List? get photo => _photoContent;

  PersonalFile? get resume => _resumeFile;

  /// Lit les fichiers de ce compte ; `null` : personne n'est connecté.
  Future<void> open(String? owner) async {
    if (owner == _owner) return;
    _owner = owner;
    _photoContent = null;
    _resumeFile = null;
    if (owner == null) return _notify();
    try {
      final photo = await _device.read(owner, _photo);
      final resume = await _device.read(owner, _resume);
      final name = await _device.read(owner, _resumeName);
      if (_owner != owner) return;
      _photoContent = photo;
      if (resume != null) {
        _resumeFile = (
          name: name == null ? _resume : utf8.decode(name),
          content: resume,
        );
      }
    } on Object {
      // Fichiers illisibles : la page propose d'en choisir d'autres.
    }
    _notify();
  }

  Future<void> choosePhoto() async {
    final owner = _owner;
    final photo = await _device.pickPhoto();
    if (photo == null || owner == null || owner != _owner) return;
    await _device.write(owner, _photo, photo);
    _photoContent = photo;
    _notify();
  }

  /// Capture à joindre à un paiement. Elle n'est pas gardée ici.
  Future<Uint8List?> pickProof() => _device.pickProof();

  Future<void> removePhoto() async {
    final owner = _owner;
    if (owner == null) return;
    await _device.write(owner, _photo, null);
    _photoContent = null;
    _notify();
  }

  /// Lève [ResumeRefused] si le fichier ne convient pas.
  Future<void> chooseResume() async {
    final owner = _owner;
    final file = await _device.pickPdf();
    if (file == null || owner == null || owner != _owner) return;
    if (file.content.length > maxResumeSize || !_isPdf(file.content)) {
      throw const ResumeRefused();
    }
    await _device.write(owner, _resume, file.content);
    await _device.write(owner, _resumeName, utf8.encode(file.name));
    _resumeFile = file;
    _notify();
  }

  Future<void> removeResume() async {
    final owner = _owner;
    if (owner == null) return;
    await _device.write(owner, _resume, null);
    await _device.write(owner, _resumeName, null);
    _resumeFile = null;
    _notify();
  }

  Future<void> shareResume() async {
    if (_resumeFile case final file?) await _device.sharePdf(file);
  }

  /// Efface les fichiers d'un compte supprimé.
  Future<void> forget(String owner) async {
    try {
      await _device.clear(owner);
    } on Object {
      // Le compte n'existe plus : rien ne les montrera.
    }
  }

  static bool _isPdf(Uint8List content) =>
      content.length > 4 &&
      ascii.decode(content.sublist(0, 4), allowInvalid: true) == '%PDF';

  void _notify() {
    if (!_disposed) notifyListeners();
  }

  @override
  void dispose() {
    _disposed = true;
    super.dispose();
  }
}
