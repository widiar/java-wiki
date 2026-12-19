package local.dms.controller.image;

import local.dms.service.image.ImageService;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
public record ImageController(ImageService images) {
    @GetMapping("/api/images/{id}")
    public ResponseEntity<byte[]> get(@PathVariable UUID id, Authentication member) {
        return images.read(
                id,
                member == null
                        || member.getAuthorities().stream()
                                .noneMatch(a -> "ROLE_ADMIN".equals(a.getAuthority())));
    }
}
