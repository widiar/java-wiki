package local.dms.domain.dto;

public record MovePage(Long parent, Long space, Long before) {
    public MovePage(Long parent) {
        this(parent, null, null);
    }
}
