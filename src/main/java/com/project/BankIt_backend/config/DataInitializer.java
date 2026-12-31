package com.project.BankIt_backend.config;

import com.project.BankIt_backend.account.AccountService;
import com.project.BankIt_backend.auth.AuthenticationService;
import com.project.BankIt_backend.auth.dto.RegisterRequestDTO;
import com.project.BankIt_backend.common.exception.DuplicateUserException;
import com.project.BankIt_backend.user.Role;
import com.project.BankIt_backend.user.RoleRepository;
import com.project.BankIt_backend.user.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

//runs on every start and creates only what is missing, so a new database is ready to use
@Component
@Order(1) //before DemoDataCreator, which needs the roles and the bank account
@RequiredArgsConstructor
@Slf4j
public class DataInitializer implements CommandLineRunner {

    private final RoleRepository roleRepository;
    private final UserRepository userRepository;
    private final AccountService accountService;
    private final AuthenticationService authenticationService;

    @Value("${application.admin.username:}")
    private String adminUsername;

    @Value("${application.admin.email:}")
    private String adminEmail;

    @Value("${application.admin.password:}")
    private String adminPassword;

    @Override
    public void run(String... args) {

        createRoleIfMissing("CUSTOMER");
        createRoleIfMissing("ADMIN");

        accountService.createBankAccountIfMissing();

        createFirstAdmin();
    }

    private void createRoleIfMissing(String roleName) {

        if (roleRepository.findByRoleName(roleName).isEmpty()) {
            Role role = new Role();
            role.setRoleName(roleName);
            roleRepository.save(role);
        }
    }

    private void createFirstAdmin() {

        //only for the very first admin, other admins are added with /api/auth/register-admin
        if (userRepository.existsByRoles_RoleNameAndStatus("ADMIN", "ACTIVE")) {
            return;
        }

        if (adminUsername.isBlank() || adminEmail.isBlank() || adminPassword.isBlank()) {
            log.warn("There is no admin yet. Set ADMIN_USERNAME, ADMIN_EMAIL and ADMIN_PASSWORD in .env to create one");
            return;
        }

        if (adminPassword.length() < 8 || adminPassword.length() > 72) {
            log.warn("First admin was not created, ADMIN_PASSWORD must be 8 to 72 characters long");
            return;
        }

        RegisterRequestDTO admin = new RegisterRequestDTO();
        admin.setFullName("Administrator");
        admin.setUsername(adminUsername);
        admin.setEmail(adminEmail);
        admin.setPassword(adminPassword);

        try {
            authenticationService.registerAdmin(admin);
            log.info("First admin created");
        } catch (DuplicateUserException ex) {
            log.warn("First admin was not created: {}", ex.getMessage());
        }
    }
}
