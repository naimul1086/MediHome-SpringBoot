package com.medihome;

import com.medihome.config.AppProperties;
import com.medihome.dto.AuthDtos;
import com.medihome.email.EmailService;
import com.medihome.entity.User;
import com.medihome.exception.BadRequestException;
import com.medihome.exception.ForbiddenException;
import com.medihome.mapper.MediHomeMapper;
import com.medihome.repository.CartItemRepository;
import com.medihome.repository.UserRepository;
import com.medihome.security.JwtService;
import com.medihome.service.AuthService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceUnitTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private CartItemRepository cartItemRepository;
    @Mock
    private EmailService emailService;

    private PasswordEncoder passwordEncoder;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder();
        AppProperties props = new AppProperties();
        JwtService jwtService = new JwtService(props);
        authService = new AuthService(
                userRepository, cartItemRepository, passwordEncoder, jwtService, emailService, new MediHomeMapper(), props
        );
    }

    @Test
    void signupRejectsMismatchedPasswords() {
        AuthDtos.SignupRequest req = new AuthDtos.SignupRequest(
                "Alice", "alice@example.com", "01700000000", "secret123", "different"
        );
        assertThrows(BadRequestException.class, () -> authService.signup(req));
        verify(userRepository, never()).save(any());
    }

    @Test
    void signupHashesPasswordAndSendsVerificationCode() {
        when(userRepository.findByEmailIgnoreCase("alice@example.com")).thenReturn(Optional.empty());
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(10L);
            return u;
        });

        AuthDtos.AuthResponse resp = authService.signup(
                new AuthDtos.SignupRequest("Alice", "alice@example.com", "01700000000", "secret123", "secret123")
        );

        assertTrue(resp.success());
        verify(emailService, times(1)).sendVerificationEmail(eq("alice@example.com"), eq("Alice"), anyString());
    }

    @Test
    void loginRejectsUnverifiedUser() {
        User u = new User();
        u.setId(1L);
        u.setEmail("unverified@example.com");
        u.setPassword(passwordEncoder.encode("secret123"));
        u.setVerified(false);
        when(userRepository.findByEmailIgnoreCase("unverified@example.com")).thenReturn(Optional.of(u));

        assertThrows(ForbiddenException.class, () ->
                authService.login(new AuthDtos.LoginRequest("unverified@example.com", "secret123"))
        );
    }

    @Test
    void verifyRejectsExpiredCode() {
        User u = new User();
        u.setEmail("alice@example.com");
        u.setVerificationCode("123456");
        u.setCodeExpiry(LocalDateTime.now().minusMinutes(1));
        when(userRepository.findByEmailIgnoreCase("alice@example.com")).thenReturn(Optional.of(u));

        assertThrows(BadRequestException.class, () ->
                authService.verify(new AuthDtos.VerifyRequest("alice@example.com", "123456"))
        );
    }
}
