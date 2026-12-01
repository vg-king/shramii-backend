package com.shramii.user;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true")
class DemoDataSeeder implements CommandLineRunner {
    private final UserRepository users;
    private final PasswordEncoder encoder;

    @Override
    public void run(String... args) {
        seed("Demo Admin", "admin@shramii.com", "Admin@123", Role.ADMIN);
        seed("Demo Agent", "agent@shramii.com", "Agent@123", Role.AGENT);
        seed("Demo Customer", "customer@shramii.com", "Customer@123", Role.CUSTOMER);
    }

    private void seed(String name, String email, String password, Role role) {
        if (users.existsByEmail(email)) {
            return;
        }
        AppUser u = new AppUser();
        u.setName(name);
        u.setEmail(email);
        u.setPasswordHash(encoder.encode(password));
        u.setRole(role);
        users.save(u);
    }
}
