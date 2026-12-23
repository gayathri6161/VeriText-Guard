package com.veritextguard.config;

import com.veritextguard.entity.AccountStatus;
import com.veritextguard.entity.RoleEntity;
import com.veritextguard.entity.RoleName;
import com.veritextguard.entity.UserEntity;
import com.veritextguard.repository.RoleRepository;
import com.veritextguard.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DataAccessException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

/**
 * Optionally provisions an initial active administrator if explicit env vars are set
 * and no active administrator exists yet. Never uses hardcoded credentials.
 */
@Component
@Order(1)
public class BootstrapAdminRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(BootstrapAdminRunner.class);

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.bootstrap-admin.email:}")
    private String adminEmail;

    @Value("${app.bootstrap-admin.password:}")
    private String adminPassword;

    @Value("${app.bootstrap-admin.full-name:System Administrator}")
    private String adminFullName;

    public BootstrapAdminRunner(
            UserRepository userRepository,
            RoleRepository roleRepository,
            PasswordEncoder passwordEncoder
    ) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!StringUtils.hasText(adminEmail) || !StringUtils.hasText(adminPassword)) {
            return;
        }
        try {
            if (userRepository.countActiveAdmins() > 0) {
                return;
            }
            String normalizedEmail = adminEmail.trim().toLowerCase(Locale.ROOT);
            if (userRepository.existsByEmail(normalizedEmail)) {
                return;
            }
            RoleEntity adminRole = roleRepository.findByRoleName(RoleName.ROLE_ADMIN).orElse(null);
            if (adminRole == null) {
                log.warn("Bootstrap admin skipped because ROLE_ADMIN is not seeded yet.");
                return;
            }
            Instant now = Instant.now();
            UserEntity admin = new UserEntity(
                    UUID.randomUUID(),
                    normalizedEmail,
                    adminFullName.trim(),
                    passwordEncoder.encode(adminPassword),
                    adminRole.roleId(),
                    RoleName.ROLE_ADMIN,
                    AccountStatus.ACTIVE,
                    now,
                    now
            );
            userRepository.save(admin);
            log.info("Bootstrapped initial administrator account for {}", normalizedEmail);
        } catch (DataAccessException ex) {
            log.warn("Bootstrap admin check skipped because PostgreSQL schema is not reachable yet.");
        }
    }
}
