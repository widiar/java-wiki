package local.dms;

import java.util.List;

import local.dms.identity.ProvisionAccount;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootApplication
public class DmsApplication {
    public static void main(String[] args) {
        if (List.of(args).contains("--provision")) {
            var app = new SpringApplication(DmsApplication.class);
            app.setWebApplicationType(WebApplicationType.NONE);
            try (var context = app.run(args)) {
                new ProvisionAccount(context.getBean(JdbcTemplate.class)).prompt();
            }
            return;
        }
        SpringApplication.run(DmsApplication.class, args);
    }
}
