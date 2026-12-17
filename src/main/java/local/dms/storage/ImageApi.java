package local.dms.storage;

import org.springframework.security.core.Authentication;
import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
record ImageApi(ImageStore images) {
    @GetMapping("/api/images/{id}")
    ResponseEntity<byte[]> get(@PathVariable UUID id, Authentication member) {
        return images.read(id, member == null || member.getAuthorities().stream().noneMatch(a -> "ROLE_ADMIN".equals(a.getAuthority())));
    }
}
