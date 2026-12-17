package local.dms.domain.dto;




public record PageDetails(
        long id, String title, String content, String author, String modified, String visibility) {}
