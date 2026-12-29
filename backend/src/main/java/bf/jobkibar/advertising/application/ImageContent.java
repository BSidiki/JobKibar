package bf.jobkibar.advertising.application;

import java.io.InputStream;

/** @param stream à fermer par l'appelant */
public record ImageContent(String contentType, long size, InputStream stream) {
}
