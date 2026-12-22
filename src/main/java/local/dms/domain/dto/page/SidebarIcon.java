package local.dms.domain.dto.page;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Emoji for a space or page in the sidebar; null restores the default icon. */
public record SidebarIcon(String icon) {
    public SidebarIcon {
        if (icon != null && (icon.isBlank() || icon.length() > 32)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
    }
}
