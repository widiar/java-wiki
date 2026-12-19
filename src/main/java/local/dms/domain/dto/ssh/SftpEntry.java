package local.dms.domain.dto.ssh;

public record SftpEntry(String name, String path, boolean dir, long size, long modified) {}
