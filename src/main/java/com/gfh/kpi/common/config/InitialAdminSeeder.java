package com.gfh.kpi.common.config;

import com.gfh.kpi.user.Role;
import com.gfh.kpi.user.User;
import com.gfh.kpi.user.UserRepository;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Seeds the initial ADMIN account on first startup from {@code INITIAL_ADMIN_EMAIL} /
 * {@code INITIAL_ADMIN_PASSWORD}. The account is forced to change its password at first
 * login ({@code passwordUpdatedAt} set to the epoch, i.e. already expired).
 */
@Component
public class InitialAdminSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(InitialAdminSeeder.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AppProperties props;

    public InitialAdminSeeder(UserRepository userRepository, PasswordEncoder passwordEncoder,
                              AppProperties props) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.props = props;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (userRepository.existsByRole(Role.ADMIN)) {
            return;
        }
        String email = props.initialAdmin().email();
        String password = props.initialAdmin().password();
        if (email == null || email.isBlank() || password == null || password.isBlank()) {
            log.warn("No ADMIN account exists and INITIAL_ADMIN_EMAIL/PASSWORD are not set — "
                    + "skipping admin seed.");
            return;
        }
        User admin = new User();
        admin.setFullName("System Administrator");
        admin.setEmail(email.toLowerCase());
        admin.setPasswordHash(passwordEncoder.encode(password));
        admin.setRole(Role.ADMIN);
        admin.setPosition("Administrator");
        admin.setActive(true);
        admin.setPasswordUpdatedAt(Instant.EPOCH);
        userRepository.save(admin);
        log.info("Seeded initial ADMIN account: {} (password change required at first login)", email);
    }
}
