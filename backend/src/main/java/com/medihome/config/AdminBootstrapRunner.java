package com.medihome.config;

import com.medihome.entity.User;
import com.medihome.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class AdminBootstrapRunner implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrapRunner.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AppProperties properties;

    public AdminBootstrapRunner(UserRepository userRepository, PasswordEncoder passwordEncoder, AppProperties properties) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.properties = properties;
    }

    @Override
    public void run(String... args) {
        String email = properties.getBootstrap().getAdminEmail();
        String rawPassword = properties.getBootstrap().getAdminPassword();
        if (email == null || email.isBlank() || rawPassword == null || rawPassword.isBlank()) {
            return;
        }
        String normalizedEmail = email.trim().toLowerCase();
        User admin = userRepository.findByEmailIgnoreCase(normalizedEmail).orElseGet(User::new);
        admin.setName(properties.getBootstrap().getAdminName());
        admin.setEmail(normalizedEmail);
        admin.setPassword(passwordEncoder.encode(rawPassword));
        admin.setRole("admin");
        admin.setVerified(true);
        userRepository.save(admin);
        log.info("Provisioned bootstrap admin account for {}", normalizedEmail);
    }
}
