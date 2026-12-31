import 'dart:convert';
import 'dart:io';

import 'package:file_selector/file_selector.dart';
import 'package:flutter/foundation.dart';
import 'package:flutter_file_dialog/flutter_file_dialog.dart';
import 'package:image_picker/image_picker.dart';
import 'package:path_provider/path_provider.dart';
import 'package:share_plus/share_plus.dart';

import 'cv.dart';
import 'interview_guide.dart';
import 'cv_review.dart';
import 'interview_practice.dart';
import 'letter.dart';
import 'models.dart';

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

  /// Enregistre le fichier là où la personne le choisit. Faux si elle renonce.
  Future<bool> savePdf(PersonalFile file);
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
      // Une coupure pendant l'écriture laisse l'ancien fichier intact.
      final draft = File('${file.path}.tmp');
      await draft.writeAsBytes(content, flush: true);
      await draft.rename(file.path);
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

  @override
  Future<bool> savePdf(PersonalFile file) async =>
      await FlutterFileDialog.saveFile(
        params: SaveFileDialogParams(
          data: file.content,
          fileName: file.name,
          mimeTypesFilter: const ['application/pdf'],
        ),
      ) !=
      null;
}

/// Document joint à une candidature.
class SentFile {
  SentFile(this.name, Uint8List this.content)
    : id = '${DateTime.now().microsecondsSinceEpoch}-${_count++}',
      size = content.length;

  SentFile._read(Json json)
    : id = json['id'] as String,
      name = json['name'] as String,
      size = json['size'] as int,
      content = null;

  /// Nombre de documents gardés pour une candidature.
  static const maxCount = 10;
  static int _count = 0;

  final String id;
  final String name;
  final int size;

  /// `null` une fois écrit sur le téléphone : il se relit avec [PersonalFiles.sentFileContent].
  final Uint8List? content;

  Json _toJson() => {'id': id, 'name': name, 'size': size};
}

/// Fichier trop lourd, ou qui n'est pas un PDF.
class ResumeRefused implements Exception {
  const ResumeRefused();
}

/// Photo, CV en PDF, CV saisi et documents envoyés du compte ouvert, gardés sur ce téléphone seulement. Un autre compte ne les voit pas.
class PersonalFiles extends ChangeNotifier {
  PersonalFiles(this._device);

  static const _photo = 'photo';
  static const _resume = 'cv.pdf';
  static const _resumeName = 'cv-nom';
  static const _cvName = 'cv-saisi.json';

  final DeviceFiles _device;
  String? _owner;
  Uint8List? _photoContent;
  PersonalFile? _resumeFile;
  Cv? _cv;
  bool _cvChanged = false;
  Future<void>? _cvWriting;
  Future<void>? _writing;
  bool _disposed = false;

  Uint8List? get photo => _photoContent;

  PersonalFile? get resume => _resumeFile;

  /// CV saisi dans l'application, ou `null`.
  Cv? get cv => _cv;

  /// Lit les fichiers de ce compte ; `null` : personne n'est connecté.
  Future<void> open(String? owner) async {
    if (owner == _owner) return;
    _owner = owner;
    _photoContent = null;
    _resumeFile = null;
    _cv = null;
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
    try {
      final cv = await _device.read(owner, _cvName);
      if (_owner != owner) return;
      if (cv != null) _cv ??= Cv.fromJson(jsonDecode(utf8.decode(cv)) as Json);
    } on Object {
      // CV illisible : la personne en commence un autre.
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
    final file = await pickPdf();
    if (file == null || owner == null || owner != _owner) return;
    await _device.write(owner, _resume, file.content);
    await _device.write(owner, _resumeName, utf8.encode(file.name));
    _resumeFile = file;
    _notify();
  }

  /// PDF choisi sur le téléphone, ou `null`. Refuse un autre format et un fichier trop lourd.
  Future<PersonalFile?> pickPdf() async {
    final file = await _device.pickPdf();
    if (file != null &&
        (file.content.length > maxResumeSize || !_isPdf(file.content))) {
      throw const ResumeRefused();
    }
    return file;
  }

  static String _sentIndex(String noticeId) => 'candidature-$noticeId.json';

  static String _sentName(String noticeId, String id) =>
      'candidature-$noticeId-$id.pdf';

  /// Documents envoyés avec cette candidature.
  Future<List<SentFile>> sentFiles(String noticeId) async {
    final owner = _owner;
    if (owner == null) return const [];
    final index = await _device.read(owner, _sentIndex(noticeId));
    if (index == null) return const [];
    return [
      for (final file in jsonDecode(utf8.decode(index)) as List)
        SentFile._read(file as Json),
    ];
  }

  Future<PersonalFile> readSentFile(String noticeId, SentFile file) async {
    final owner = _owner;
    final content =
        file.content ??
        (owner == null
            ? null
            : await _device.read(owner, _sentName(noticeId, file.id)));
    if (content == null) throw StateError('document absent');
    return (name: file.name, content: content);
  }

  /// Remplace les documents de cette candidature. La liste est écrite après les nouveaux et avant l'effacement des anciens :
  /// interrompue, l'opération ne perd aucun document cité.
  Future<void> saveSentFiles(String noticeId, List<SentFile> files) async {
    final owner = _owner;
    if (owner == null) return;
    List<SentFile> before;
    try {
      before = await sentFiles(noticeId);
    } on Object {
      // Liste illisible : elle est remplacée.
      before = const [];
    }
    for (final file in files) {
      if (file.content case final content?) {
        await _device.write(owner, _sentName(noticeId, file.id), content);
      }
    }
    await _device.write(
      owner,
      _sentIndex(noticeId),
      files.isEmpty
          ? null
          : utf8.encode(jsonEncode([for (final file in files) file._toJson()])),
    );
    final kept = {for (final file in files) file.id};
    for (final file in before) {
      if (!kept.contains(file.id)) {
        await _device.write(owner, _sentName(noticeId, file.id), null);
      }
    }
  }

  static const _practiceName = 'entretien-simule.json';
  static const _cvReviewName = 'cv-propositions.json';

  static String _letterName(String noticeId) => 'lettre-$noticeId.json';

  /// Lettre rédigée pour cette offre, ou `null`.
  Future<Letter?> letter(String noticeId) async {
    final owner = _owner;
    if (owner == null) return null;
    try {
      final content = await _device.read(owner, _letterName(noticeId));
      return content == null
          ? null
          : Letter.fromJson(jsonDecode(utf8.decode(content)) as Json);
    } on Object {
      // Lettre illisible : la personne en demande une autre.
      return null;
    }
  }

  /// `null` efface la lettre. Les écritures se suivent : la dernière l'emporte.
  Future<void> saveLetter(String noticeId, Letter? letter) {
    final owner = _owner;
    if (owner == null) return Future.value();
    return _writeInOrder(owner, _letterName(noticeId), letter?.toJson());
  }

  Future<CvReview?> cvReview() async {
    final owner = _owner;
    if (owner == null) return null;
    try {
      final content = await _device.read(owner, _cvReviewName);
      return content == null
          ? null
          : CvReview.fromJson(jsonDecode(utf8.decode(content)) as Json);
    } on Object {
      // Propositions illisibles : la personne en demande d'autres.
      return null;
    }
  }

  Future<void> saveCvReview(CvReview review) {
    final owner = _owner;
    if (owner == null) return Future.value();
    return _writeInOrder(owner, _cvReviewName, review.toJson());
  }

  Future<InterviewPractice?> practice() async {
    final owner = _owner;
    if (owner == null) return null;
    try {
      final content = await _device.read(owner, _practiceName);
      return content == null
          ? null
          : InterviewPractice.fromJson(
              jsonDecode(utf8.decode(content)) as Json,
            );
    } on Object {
      // Entretien illisible : la personne en commence un autre.
      return null;
    }
  }

  Future<void> savePractice(InterviewPractice practice) {
    final owner = _owner;
    if (owner == null) return Future.value();
    return _writeInOrder(owner, _practiceName, practice.toJson());
  }

  Future<void> _writeInOrder(String owner, String name, Json? json) {
    final content = json == null ? null : utf8.encode(jsonEncode(json));
    final previous = _writing;
    return _writing = () async {
      try {
        await previous;
      } on Object {
        // Déjà signalé à la page qui l'avait demandée.
      }
      await _device.write(owner, name, content);
    }();
  }

  /// Dernières fiches d'entretien reçues, pour les relire sans réseau.
  Future<List<InterviewGuide>?> guides(String language) async {
    final owner = _owner;
    if (owner == null) return null;
    try {
      final content = await _device.read(owner, 'entretiens-$language.json');
      if (content == null) return null;
      return [
        for (final guide in jsonDecode(utf8.decode(content)) as List)
          InterviewGuide.fromJson(guide as Json),
      ];
    } on Object {
      return null;
    }
  }

  Future<void> keepGuides(String language, Uint8List content) async {
    final owner = _owner;
    if (owner == null) return;
    try {
      await _device.write(owner, 'entretiens-$language.json', content);
    } on Object {
      // Mémoire pleine : les fiches se lisent encore avec le réseau.
    }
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

  /// Commence un CV ; il n'est écrit qu'au premier [saveCv].
  Cv startCv({String? name, String? email, String? phone}) =>
      _cv = Cv(name: name ?? '', email: email ?? '', phone: phone ?? '');

  /// Écrit le CV tel qu'il est maintenant. Les frappes rapprochées ne font qu'une écriture, et la dernière l'emporte.
  Future<void> saveCv() {
    _cvChanged = true;
    _notify();
    return _cvWriting ??= _writeCv().whenComplete(() => _cvWriting = null);
  }

  Future<void> _writeCv() async {
    while (_cvChanged) {
      _cvChanged = false;
      final (owner, cv) = (_owner, _cv);
      if (owner == null || cv == null) return;
      await _device.write(owner, _cvName, utf8.encode(jsonEncode(cv)));
    }
  }

  Future<void> removeCv() async {
    final owner = _owner;
    _cv = null;
    try {
      await _cvWriting;
    } on Object {
      // Rien à garder de cette écriture.
    }
    if (owner != null) {
      await _device.write(owner, _cvName, null);
      await _writeInOrder(owner, _cvReviewName, null);
    }
    _notify();
  }

  Future<void> sharePdf(PersonalFile file) => _device.sharePdf(file);

  Future<bool> savePdf(PersonalFile file) => _device.savePdf(file);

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
