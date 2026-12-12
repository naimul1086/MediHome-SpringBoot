package com.medihome.security;

import com.medihome.config.AppProperties;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtFilter;
    private final AppProperties properties;

    public SecurityConfig(JwtAuthenticationFilter jwtFilter, AppProperties properties) {
        this.jwtFilter = jwtFilter;
        this.properties = properties;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .csrf(csrf -> csrf.disable())
            .cors(cors -> cors.configurationSource(corsConfigurationSource()))
            .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .exceptionHandling(ex -> ex
                .authenticationEntryPoint((req, res, authEx) -> {
                    res.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                    res.setContentType("application/json");
                    res.getWriter().write("{\"success\":false,\"message\":\"Authentication required\"}");
                })
                .accessDeniedHandler((req, res, deniedEx) -> {
                    res.setStatus(HttpServletResponse.SC_FORBIDDEN);
                    res.setContentType("application/json");
                    res.getWriter().write("{\"success\":false,\"message\":\"Admin privileges required\"}");
                })
            )
            .authorizeHttpRequests(auth -> auth
                .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                .requestMatchers(HttpMethod.GET,
                    "/",
                    "/index.html",
                    "/favicon.ico",
                    "/css/**",
                    "/js/**",
                    "/assets/**",
                    "/pages/**",
                    "/translations/**",
                    "/login",
                    "/signup",
                    "/verify",
                    "/medicines",
                    "/medicine_details",
                    "/medicine_details/**",
                    "/cart",
                    "/checkout",
                    "/order_confirmation",
                    "/invoice",
                    "/dashboard",
                    "/upload_prescription",
                    "/prescription_upload",
                    "/submit_review",
                    "/about",
                    "/services",
                    "/contact",
                    "/customer",
                    "/admin_dashboard",
                    "/admin_chat",
                    "/coming-soon",
                    "/error"
                ).permitAll()
                .requestMatchers(
                    "/api/auth/signup",
                    "/api/auth/verify",
                    "/api/auth/resend-verification",
                    "/api/auth/login",
                    "/api/auth/logout",
                    "/api/auth/admin-bootstrap-status",
                    "/api/auth/bootstrap-admin",
                    "/api/home",
                    "/api/medicines/**",
                    "/api/contact",
                    "/api/newsletter/subscribe",
                    "/api/files/uploads/**",
                    "/actuator/health",
                    "/ws/**"
                ).permitAll()
                .requestMatchers("/api/admin/**").hasRole("ADMIN")
                .anyRequest().authenticated()
            )
            .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration cfg = new CorsConfiguration();
        Set<String> patterns = new LinkedHashSet<>(properties.getCors().getAllowedOrigins());
        String appUrl = System.getenv("APP_URL");
        if (appUrl != null && !appUrl.isBlank()) {
            patterns.add(appUrl.trim());
        }
        patterns.add("http://localhost:*");
        patterns.add("http://127.0.0.1:*");
        patterns.add("http://192.168.*:*");
        patterns.add("http://10.*:*");
        patterns.add("http://172.*:*");
        patterns.add("http://*.local:*");
        patterns.add("https://*.run.app");
        patterns.add("https://*.googleusercontent.com");
        cfg.setAllowedOriginPatterns(List.copyOf(patterns));
        cfg.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        cfg.setAllowedHeaders(List.of("Authorization", "Content-Type", "X-Requested-With"));
        cfg.setAllowCredentials(true);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", cfg);
        return source;
    }
}
