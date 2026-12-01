package com.shramii;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

import com.shramii.security.AuthDtos.AuthResponse;
import com.shramii.security.AuthDtos.LoginRequest;
import com.shramii.security.AuthService;
import com.shramii.security.JwtService;
import com.shramii.security.LoginRateLimiter;
import com.shramii.user.AppUser;
import com.shramii.user.Role;
import com.shramii.user.UserRepository;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {
    @Mock UserRepository users;
    @Mock PasswordEncoder encoder;
    @Mock JwtService jwt;
    @Mock LoginRateLimiter limiter;
    @InjectMocks AuthService service;

    @Test
    void loginSuccessReturnsToken() {
        AppUser u = TestData.user(1L, Role.CUSTOMER);
        when(users.findByEmail("user1@test.com")).thenReturn(Optional.of(u));
        when(encoder.matches("Passw0rd!", "hash")).thenReturn(true);
        when(jwt.generate(u)).thenReturn("token-123");

        AuthResponse res = service.login(new LoginRequest("user1@test.com", "Passw0rd!"), "127.0.0.1");

        assertEquals("token-123", res.token());
        assertEquals(Role.CUSTOMER, res.role());
    }

    @Test
    void loginWithWrongPasswordFails() {
        AppUser u = TestData.user(1L, Role.CUSTOMER);
        when(users.findByEmail("user1@test.com")).thenReturn(Optional.of(u));
        when(encoder.matches("wrong", "hash")).thenReturn(false);

        assertThrows(BadCredentialsException.class,
                () -> service.login(new LoginRequest("user1@test.com", "wrong"), "127.0.0.1"));
    }

    @Test
    void loginWithUnknownEmailFailsWithSameError() {
        when(users.findByEmail("nobody@test.com")).thenReturn(Optional.empty());

        assertThrows(BadCredentialsException.class,
                () -> service.login(new LoginRequest("nobody@test.com", "x"), "127.0.0.1"));
    }
}
