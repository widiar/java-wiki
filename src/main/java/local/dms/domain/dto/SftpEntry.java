package local.dms.domain.dto;

public record SftpEntry(String name, String path, boolean dir, long size, long modified) {}
