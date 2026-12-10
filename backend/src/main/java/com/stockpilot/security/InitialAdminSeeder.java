package com.stockpilot.security;

import com.stockpilot.user.Role;
import com.stockpilot.user.UserEntity;
import com.stockpilot.user.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
public class InitialAdminSeeder {
    @Bean
    ApplicationRunner seedAdministrator(UserRepository users, PasswordEncoder encoder,
                                         @Value("${app.seed.admin-email}") String email,
                                         @Value("${app.seed.admin-password}") String password,
                                         @Value("${app.seed.admin-name}") String name) {
        return args -> {
            if (email.isBlank() && password.isBlank()) return;
            if (email.isBlank() || password.isBlank() || password.length() < 12) {
                throw new IllegalStateException("Set both SEED_ADMIN_EMAIL and a SEED_ADMIN_PASSWORD of at least 12 characters.");
            }
            if (!users.existsByEmailIgnoreCase(email)) {
                users.save(new UserEntity(name, email, encoder.encode(password), Role.ADMIN));
            }
        };
    }
}
