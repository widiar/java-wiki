package local.dms;

import local.dms.repository.identity.AccountRepository;
import local.dms.service.identity.ProvisionService;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import java.util.List;

/**
 * Entry point.
 *
 * <p>Started with {@code --provision}, it boots without a web server and asks on the terminal for
 * the first admin account, then exits. Otherwise it starts the web application.
 */
@SpringBootApplication
public class DmsApplication {
    static void main(String[] args) {
        if (List.of(args).contains("--provision")) {
            var app = new SpringApplication(DmsApplication.class);
            app.setWebApplicationType(WebApplicationType.NONE);
            try (var context = app.run(args)) {
                new ProvisionService(context.getBean(AccountRepository.class)).prompt();
            }
            return;
        }
        SpringApplication.run(DmsApplication.class, args);
    }
}
