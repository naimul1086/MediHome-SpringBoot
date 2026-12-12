package com.medihome.service;

import com.medihome.config.AppProperties;
import com.medihome.dto.AuthDtos;
import com.medihome.email.EmailService;
import com.medihome.entity.User;
import com.medihome.exception.BadRequestException;
import com.medihome.exception.ForbiddenException;
import com.medihome.exception.ResourceNotFoundException;
import com.medihome.exception.UnauthorizedException;
import com.medihome.mapper.MediHomeMapper;
import com.medihome.repository.CartItemRepository;
import com.medihome.repository.UserRepository;
import com.medihome.security.JwtService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;

@Service
public class AuthService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final CartItemRepository cartItemRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final EmailService emailService;
    private final MediHomeMapper mapper;
    private final AppProperties properties;

    public AuthService(
            UserRepository userRepository,
            CartItemRepository cartItemRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            EmailService emailService,
            MediHomeMapper mapper,
            AppProperties properties
    ) {
        this.userRepository = userRepository;
        this.cartItemRepository = cartItemRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.emailService = emailService;
        this.mapper = mapper;
        this.properties = properties;
    }

    @Transactional
    public AuthDtos.AuthResponse signup(AuthDtos.SignupRequest req) {
        if (!req.password().equals(req.confirmPassword())) {
            throw new BadRequestException("Passwords do not match");
        }

        String normalizedEmail = req.email().trim().toLowerCase();
        User existing = userRepository.findByEmailIgnoreCase(normalizedEmail).orElse(null);

        if (existing != null && existing.isVerified()) {
            throw new BadRequestException("Email already registered");
        }

        String code = String.format("%06d", RANDOM.nextInt(1_000_000));
        LocalDateTime expiry = LocalDateTime.now().plusMinutes(10);
        String hashedPassword = passwordEncoder.encode(req.password());

        User user = existing != null ? existing : new User();
        user.setName(req.name().trim());
        user.setEmail(normalizedEmail);
        user.setPhone(req.phone() != null ? req.phone().trim() : null);
        user.setPassword(hashedPassword);
        user.setVerified(false);
        user.setVerificationCode(code);
        user.setCodeExpiry(expiry);
        if (user.getRole() == null || user.getRole().isBlank()) {
            user.setRole("customer");
        }
        User saved = userRepository.save(user);

        boolean delivered = emailService.sendVerificationEmail(normalizedEmail, saved.getName(), code);
        String devCode = delivered ? null : code;
        String message = delivered
                ? "Verification code sent to your email"
                : "Verification code generated (preview mode)";

        return new AuthDtos.AuthResponse(
                true,
                message,
                null,
                mapper.toUserDto(saved),
                0,
                "/pages/verify.html?email=" + normalizedEmail + "&name=" + saved.getName(),
                delivered,
                devCode
        );
    }

    @Transactional
    public AuthDtos.AuthResponse resendVerification(AuthDtos.ResendVerificationRequest req) {
        String normalizedEmail = req.email().trim().toLowerCase();
        User user = userRepository.findByEmailIgnoreCase(normalizedEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        if (user.isVerified()) {
            throw new BadRequestException("Account is already verified");
        }

        String code = String.format("%06d", RANDOM.nextInt(1_000_000));
        user.setVerificationCode(code);
        user.setCodeExpiry(LocalDateTime.now().plusMinutes(10));
        userRepository.save(user);

        boolean delivered = emailService.sendVerificationEmail(normalizedEmail, user.getName(), code);
        String devCode = delivered ? null : code;
        String message = delivered
                ? "New verification code sent to your email"
                : "New verification code generated (preview mode)";

        return new AuthDtos.AuthResponse(
                true,
                message,
                null,
                mapper.toUserDto(user),
                0,
                null,
                delivered,
                devCode
        );
    }

    @Transactional
    public AuthDtos.AuthResponse verify(AuthDtos.VerifyRequest req) {
        String normalizedEmail = req.email().trim().toLowerCase();
        User user = userRepository.findByEmailIgnoreCase(normalizedEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        if (user.getVerificationCode() == null || !user.getVerificationCode().equals(req.code().trim())) {
            throw new BadRequestException("Invalid verification code");
        }
        if (user.getCodeExpiry() == null || user.getCodeExpiry().isBefore(LocalDateTime.now())) {
            throw new BadRequestException("Code expired");
        }

        user.setVerified(true);
        user.setVerificationCode(null);
        user.setCodeExpiry(null);
        userRepository.save(user);

        return new AuthDtos.AuthResponse(
                true,
                "Email verified successfully!",
                null,
                mapper.toUserDto(user),
                0,
                "/pages/login.html"
        );
    }

    public AuthDtos.AuthResponse login(AuthDtos.LoginRequest req) {
        String normalizedEmail = req.email().trim().toLowerCase();
        User user = userRepository.findByEmailIgnoreCase(normalizedEmail)
                .orElseThrow(() -> new UnauthorizedException("Invalid email or password"));

        if (!user.isVerified()) {
            throw new ForbiddenException("Please verify your email before login");
        }

        if (!passwordEncoder.matches(req.password(), user.getPassword())) {
            throw new UnauthorizedException("Invalid email or password");
        }

        String token = jwtService.generateToken(user.getId(), user.getEmail(), user.getName(), user.getRole());
        long cartCount = cartItemRepository.countByUserId(user.getId());
        String redirect = "admin".equalsIgnoreCase(user.getRole())
                ? "/pages/admin-dashboard.html"
                : "/index.html";

        return new AuthDtos.AuthResponse(
                true,
                "Login successful!",
                token,
                mapper.toUserDto(user),
                cartCount,
                redirect
        );
    }

    public AuthDtos.AuthResponse me(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        long cartCount = cartItemRepository.countByUserId(userId);
        return new AuthDtos.AuthResponse(true, "Authenticated", null, mapper.toUserDto(user), cartCount, null);
    }

    public boolean isAdminBootstrapRequired() {
        boolean hasAdmin = userRepository.findAll().stream()
                .anyMatch(u -> "admin".equalsIgnoreCase(u.getRole()));
        boolean envConfigured = properties.getBootstrap().getAdminPassword() != null
                && !properties.getBootstrap().getAdminPassword().isBlank();
        return !hasAdmin && !envConfigured;
    }

    @Transactional
    public AuthDtos.AuthResponse bootstrapAdmin(AuthDtos.BootstrapAdminRequest req) {
        if (!isAdminBootstrapRequired()) {
            throw new ForbiddenException("Admin account already configured");
        }
        String email = req.email().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new BadRequestException("Email already registered");
        }
        User admin = new User();
        admin.setName(req.name().trim());
        admin.setEmail(email);
        admin.setPassword(passwordEncoder.encode(req.password()));
        admin.setRole("admin");
        admin.setVerified(true);
        User saved = userRepository.save(admin);

        String token = jwtService.generateToken(saved.getId(), saved.getEmail(), saved.getName(), saved.getRole());
        return new AuthDtos.AuthResponse(
                true,
                "Admin account initialized successfully",
                token,
                mapper.toUserDto(saved),
                0,
                "/pages/admin-dashboard.html"
        );
    }
}
