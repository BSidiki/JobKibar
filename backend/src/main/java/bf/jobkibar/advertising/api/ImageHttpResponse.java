package bf.jobkibar.advertising.api;

import bf.jobkibar.advertising.application.ImageContent;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

final class ImageHttpResponse {

    private ImageHttpResponse() {
    }

    static ResponseEntity<InputStreamResource> of(ImageContent image, CacheControl cache) {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(image.contentType()))
                .contentLength(image.size())
                .cacheControl(cache)
                .body(new InputStreamResource(image.stream()));
    }
}
