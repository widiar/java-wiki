package local.dms.domain.dto.page;




public record PageDetails(
        long id, String title, String content, String author, String modified, String visibility) {}
