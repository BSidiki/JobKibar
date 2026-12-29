package bf.jobkibar.advertising.application;

import bf.jobkibar.common.exception.ApiException;
import bf.jobkibar.common.exception.FieldViolation;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.MemoryCacheImageInputStream;

/**
 * Image reçue, contrôlée d'après son contenu : ni l'extension ni le type annoncé ne sont crus. Les limites protègent
 * les forfaits mobiles et empêchent une publicité d'occuper tout l'écran.
 */
record BannerFile(String contentType, String extension, int width, int height) {

    static final int MAX_SIZE = 500 * 1024;
    private static final int MIN_WIDTH = 600;
    private static final int MAX_WIDTH = 2400;

    static BannerFile read(byte[] content) {
        if (content.length == 0) {
            throw invalid("Empty", "Le fichier est vide.");
        }
        if (content.length > MAX_SIZE) {
            throw invalid("TooLarge", "Cette image est trop lourde : 500 Ko au plus.");
        }
        BannerFile file = readHeader(content);
        // Largeur entre une fois et demie et quatre fois la hauteur.
        if (file.width < MIN_WIDTH || file.width > MAX_WIDTH
                || 2 * file.width < 3 * file.height || file.width > 4 * file.height) {
            throw invalid("Dimensions", "Cette image fait " + file.width + " × " + file.height + " pixels. Il faut une "
                    + "largeur de 600 à 2400 pixels, et de 1,5 à 4 fois la hauteur : par exemple 1200 × 600.");
        }
        return file;
    }

    /** Ne lit que l'en-tête : une image énorme n'est jamais décompressée. */
    private static BannerFile readHeader(byte[] content) {
        try (ImageInputStream input = new MemoryCacheImageInputStream(new ByteArrayInputStream(content))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (readers.hasNext()) {
                ImageReader reader = readers.next();
                try {
                    String format = reader.getFormatName().toLowerCase(Locale.ROOT);
                    if (format.equals("jpeg") || format.equals("png")) {
                        reader.setInput(input, true, true);
                        return new BannerFile("image/" + format, format.equals("png") ? "png" : "jpg",
                                reader.getWidth(0), reader.getHeight(0));
                    }
                } finally {
                    reader.dispose();
                }
            }
        } catch (IOException | RuntimeException ex) {
            throw unreadable();
        }
        throw unreadable();
    }

    private static ApiException unreadable() {
        return invalid("NotImage", "Ce fichier n'est pas une image JPEG ou PNG lisible.");
    }

    private static ApiException invalid(String code, String message) {
        return ApiException.invalid(List.of(new FieldViolation("file", code, message)));
    }
}
