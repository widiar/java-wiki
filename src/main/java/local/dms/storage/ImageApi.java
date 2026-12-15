package local.dms.storage;

import java.io.IOException;
import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
record ImageApi(ImageStore images) {
    @GetMapping("/api/images/{id}")
    ResponseEntity<byte[]> get(@PathVariable UUID id) throws IOException {
        return images.read(id);
    }
}
