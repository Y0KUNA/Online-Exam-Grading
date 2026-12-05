package vn.edu.examgrading.identity.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import vn.edu.examgrading.identity.service.IdentityAuthService;

@Configuration
public class BootstrapAdmin {
    @Bean CommandLineRunner bootstrapAccounts(IdentityAuthService auth,
        @Value("${app.auth.bootstrap-username}") String officeUsername,
        @Value("${app.auth.bootstrap-password}") String officePassword,
        @Value("${app.auth.bootstrap-office-name}") String officeName,
        @Value("${app.auth.bootstrap-council-username}") String councilUsername,
        @Value("${app.auth.bootstrap-council-password}") String councilPassword,
        @Value("${app.auth.bootstrap-council-name}") String councilName) {
        return ignored -> {
            auth.bootstrapExamOffice(officeUsername, officePassword, officeName);
            auth.bootstrapCouncil(councilUsername, councilPassword, councilName);
        };
    }
}
