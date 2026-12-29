package bf.jobkibar.document.application;

import java.io.InputStream;

/** @param stream à fermer par l'appelant */
public record DocumentContent(String fileName, String contentType, long size, InputStream stream) {
}
