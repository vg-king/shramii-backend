package com.shramii.security;

import com.shramii.common.BadRequestException;
import com.shramii.common.ConflictException;
import com.shramii.security.AuthDtos.AuthResponse;
import com.shramii.security.AuthDtos.LoginRequest;
import com.shramii.security.AuthDtos.SignupRequest;
import com.shramii.user.AppUser;
import com.shramii.user.Role;
import com.shramii.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AuthService {
    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final JwtService jwtService;
    private final LoginRateLimiter limiter;

    public AuthResponse signup(SignupRequest req) {
        if (req.role() == Role.ADMIN) {
            throw new BadRequestException("Admin accounts cannot be self-registered");
        }
        String email = req.email().trim().toLowerCase();
        if (users.existsByEmail(email)) {
            throw new ConflictException("Email already registered");
        }
        AppUser u = new AppUser();
        u.setName(req.name().trim());
        u.setEmail(email);
        u.setPasswordHash(encoder.encode(req.password()));
        u.setRole(req.role());
        return toResponse(users.save(u));
    }

    public AuthResponse login(LoginRequest req, String clientKey) {
        limiter.check(clientKey);
        AppUser u = users.findByEmail(req.email().trim().toLowerCase())
                .filter(found -> encoder.matches(req.password(), found.getPasswordHash()))
                .orElseThrow(() -> new BadCredentialsException("Invalid credentials")); // same error for both cases
        return toResponse(u);
    }

    private AuthResponse toResponse(AppUser u) {
        return new AuthResponse(jwtService.generate(u), "Bearer", u.getId(), u.getRole());
    }
}
