package bf.jobkibar.document.application;

import bf.jobkibar.document.domain.DocumentKind;

/** Fichier reçu, pas encore contrôlé. */
public record DocumentUpload(DocumentKind kind, String fileName, byte[] content) {
}
