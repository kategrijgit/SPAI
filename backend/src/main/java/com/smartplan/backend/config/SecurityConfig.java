package com.smartplan.backend.config;

import jakarta.servlet.DispatcherType;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

@Configuration
public class SecurityConfig {
    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http.authorizeHttpRequests(authorize -> authorize
                .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                .requestMatchers(HttpMethod.OPTIONS, "/api/**").permitAll()
                // Frontend serwowany przez backend (aplikacja desktop i run-local).
                .requestMatchers(HttpMethod.GET, "/", "/index.html", "/favicon.svg",
                        "/css/**", "/js/**").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/health").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/auth/register", "/api/auth/login").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/auth/me").authenticated()
                .requestMatchers(HttpMethod.GET, "/api/tasks").authenticated()
                .requestMatchers(HttpMethod.PUT, "/api/tasks/batch").authenticated()
                .requestMatchers(HttpMethod.POST, "/api/plans/generate").authenticated()
                .requestMatchers(HttpMethod.GET, "/api/plans/history").authenticated()
                .requestMatchers(HttpMethod.POST, "/api/plans/archive").authenticated()
                .requestMatchers(HttpMethod.DELETE, "/api/plans/history/*").authenticated()
                .requestMatchers(HttpMethod.GET, "/api/settings").authenticated()
                .requestMatchers(HttpMethod.PUT, "/api/settings/ai-key").authenticated()
                .requestMatchers(HttpMethod.DELETE, "/api/settings/ai-key").authenticated()
                .requestMatchers(HttpMethod.POST, "/api/app/shutdown").authenticated()
                .anyRequest().denyAll());

        http.csrf(csrf -> csrf.disable());
        http.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS));
        http.cors(Customizer.withDefaults());
        http.oauth2ResourceServer(oauth2 -> oauth2.jwt(Customizer.withDefaults()));
        return http.build();
    }

    @Bean
    CorsConfigurationSource corsConfigurationSource(
            @Value("${spai.cors.allowed-origins}") List<String> allowedOrigins
    ) {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOriginPatterns(allowedOrigins.stream().map(String::trim).toList());
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("Content-Type", "Authorization", "Accept"));
        configuration.setAllowCredentials(false);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", configuration);
        return source;
    }
}
