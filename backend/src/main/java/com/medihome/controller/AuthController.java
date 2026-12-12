package com.medihome.controller;

import com.medihome.dto.AuthDtos;
import com.medihome.security.JwtService;
import com.medihome.security.MediHomeUserDetails;
import com.medihome.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final JwtService jwtService;

    public AuthController(AuthService authService, JwtService jwtService) {
        this.authService = authService;
        this.jwtService = jwtService;
    }

    @PostMapping("/signup")
    public ResponseEntity<AuthDtos.AuthResponse> signup(@Valid @RequestBody AuthDtos.SignupRequest req) {
        return ResponseEntity.ok(authService.signup(req));
    }

    @PostMapping("/verify")
    public ResponseEntity<AuthDtos.AuthResponse> verify(@Valid @RequestBody AuthDtos.VerifyRequest req) {
        return ResponseEntity.ok(authService.verify(req));
    }

    @PostMapping("/resend-verification")
    public ResponseEntity<AuthDtos.AuthResponse> resendVerification(
            @Valid @RequestBody AuthDtos.ResendVerificationRequest req
    ) {
        return ResponseEntity.ok(authService.resendVerification(req));
    }

    @PostMapping("/login")
    public ResponseEntity<AuthDtos.AuthResponse> login(
            @Valid @RequestBody AuthDtos.LoginRequest req,
            HttpServletRequest request
    ) {
        AuthDtos.AuthResponse resp = authService.login(req);
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, buildAuthCookie(resp.token(), request, Duration.ofDays(1)).toString())
                .body(resp);
    }

    @PostMapping("/logout")
    public ResponseEntity<Map<String, Object>> logout(HttpServletRequest request) {
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, buildAuthCookie("", request, Duration.ZERO).toString())
                .body(Map.of(
                        "success", true,
                        "message", "You have been logged out successfully"
                ));
    }

    @GetMapping("/me")
    public ResponseEntity<AuthDtos.AuthResponse> me(@AuthenticationPrincipal MediHomeUserDetails principal) {
        return ResponseEntity.ok(authService.me(principal.getId()));
    }

    @GetMapping("/ws-token")
    public ResponseEntity<Map<String, String>> wsToken(@AuthenticationPrincipal MediHomeUserDetails principal) {
        String token = jwtService.generateToken(
                principal.getId(), principal.getUsername(), principal.getName(), principal.getRole()
        );
        return ResponseEntity.ok(Map.of("token", token));
    }

    @GetMapping("/admin-bootstrap-status")
    public ResponseEntity<Map<String, Object>> bootstrapStatus() {
        return ResponseEntity.ok(Map.of("required", authService.isAdminBootstrapRequired()));
    }

    @PostMapping("/bootstrap-admin")
    public ResponseEntity<AuthDtos.AuthResponse> bootstrapAdmin(
            @Valid @RequestBody AuthDtos.BootstrapAdminRequest req,
            HttpServletRequest request
    ) {
        AuthDtos.AuthResponse resp = authService.bootstrapAdmin(req);
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, buildAuthCookie(resp.token(), request, Duration.ofDays(1)).toString())
                .body(resp);
    }

    private boolean isHttpsRequest(HttpServletRequest request) {
        if (request.isSecure()) {
            return true;
        }
        String xfProto = request.getHeader("X-Forwarded-Proto");
        if (xfProto != null && xfProto.toLowerCase().contains("https")) {
            return true;
        }
        String forwarded = request.getHeader("Forwarded");
        if (forwarded != null && forwarded.toLowerCase().contains("proto=https")) {
            return true;
        }
        String origin = request.getHeader("Origin");
        if (origin != null && origin.toLowerCase().startsWith("https://")) {
            return true;
        }
        String referer = request.getHeader("Referer");
        return referer != null && referer.toLowerCase().startsWith("https://");
    }

    private ResponseCookie buildAuthCookie(String token, HttpServletRequest request, Duration maxAge) {
        boolean isSecure = isHttpsRequest(request);
        ResponseCookie.ResponseCookieBuilder builder = ResponseCookie.from("medihome_token", token)
                .httpOnly(true)
                .path("/")
                .maxAge(maxAge);
        if (isSecure) {
            builder.secure(true).sameSite("None").partitioned(true);
        } else {
            builder.sameSite("Lax");
        }
        return builder.build();
    }
}
