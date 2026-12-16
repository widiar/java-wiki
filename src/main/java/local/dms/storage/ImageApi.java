package local.dms.storage;

import java.security.Principal;
import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
record ImageApi(ImageStore images) {
    @GetMapping("/api/images/{id}")
    ResponseEntity<byte[]> get(@PathVariable UUID id, Principal member) {
        return images.read(id, member == null);
    }
}
