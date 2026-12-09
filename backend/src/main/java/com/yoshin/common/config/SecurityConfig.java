package com.yoshin.common.config;

import jakarta.servlet.http.HttpServletResponse;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.converter.Converter;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/**
 * Stateless JWT security. Coarse role rules live here per URL area (docs/api-contract.md "Who" column);
 * ownership rules (which patient) are enforced in services via {@code PatientAccessPolicy}.
 */
@Configuration(proxyBeanMethods = false)
@EnableMethodSecurity
public class SecurityConfig {

    static final String[] PUBLIC_PATHS = {
        "/actuator/health/**", "/actuator/info",
        "/v3/api-docs/**", "/swagger-ui.html", "/swagger-ui/**",
        "/api/v1/auth/**",
        "/error"
    };

    static final String[] CLINICIAN_PATHS = {
        "/api/v1/patients/**", "/api/v1/alerts/**", "/api/v1/tasks/**",
        "/api/v1/dashboard/**", "/api/v1/alert-settings/**", "/api/v1/exercises/**"
    };

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http,
                                            Converter<Jwt, AbstractAuthenticationToken> currentUserJwtConverter)
            throws Exception {
        AuthenticationEntryPoint unauthorized = (req, res, e) -> writeProblem(res,
                HttpServletResponse.SC_UNAUTHORIZED, "unauthorized", "Unauthorized",
                "Authentication is required", req.getRequestURI());
        AccessDeniedHandler forbidden = (req, res, e) -> writeProblem(res,
                HttpServletResponse.SC_FORBIDDEN, "forbidden", "Forbidden",
                "You do not have access to this resource", req.getRequestURI());

        http
                .csrf(AbstractHttpConfigurer::disable)
                .cors(cors -> {})
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers(PUBLIC_PATHS).permitAll()
                        .requestMatchers("/api/v1/me").authenticated()
                        .requestMatchers("/api/v1/me/alerts/**").hasAnyRole("PATIENT", "FAMILY")
                        .requestMatchers("/api/v1/me/**").hasRole("PATIENT")
                        .requestMatchers(HttpMethod.GET, "/api/v1/sync/pull").hasAnyRole("PATIENT", "FAMILY")
                        .requestMatchers("/api/v1/sync/**").hasRole("PATIENT")
                        .requestMatchers("/api/v1/admin/**").hasRole("ADMIN")
                        .requestMatchers(CLINICIAN_PATHS).hasRole("CLINICIAN")
                        .anyRequest().authenticated())
                .oauth2ResourceServer(oauth -> oauth
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(currentUserJwtConverter))
                        .bearerTokenResolver(ignoreTokenOnAuthEndpoints())
                        .authenticationEntryPoint(unauthorized)
                        .accessDeniedHandler(forbidden))
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint(unauthorized)
                        .accessDeniedHandler(forbidden));
        return http.build();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /** A stale token sent along with a login or refresh request must not turn it into a 401. */
    private static BearerTokenResolver ignoreTokenOnAuthEndpoints() {
        DefaultBearerTokenResolver delegate = new DefaultBearerTokenResolver();
        return request -> request.getRequestURI().startsWith("/api/v1/auth/") ? null : delegate.resolve(request);
    }

    @Bean
    CorsConfigurationSource corsConfigurationSource(
            @Value("${yoshin.cors.allowed-origins}") List<String> allowedOrigins) {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(allowedOrigins);
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type", "Accept-Language"));
        config.setMaxAge(3600L);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", config);
        return source;
    }

    /** Security errors happen before MVC, so the problem JSON is written here directly. */
    private static void writeProblem(HttpServletResponse res, int status, String type, String title,
                                     String detail, String instance) throws java.io.IOException {
        res.setStatus(status);
        res.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        res.setCharacterEncoding("UTF-8");
        res.getWriter().write("{\"type\":\"https://yoshin.app/problems/" + type + "\","
                + "\"title\":\"" + title + "\",\"status\":" + status + ","
                + "\"detail\":\"" + detail + "\",\"instance\":\"" + jsonEscape(instance) + "\"}");
    }

    private static String jsonEscape(String s) {
        return s == null ? "" : s.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
