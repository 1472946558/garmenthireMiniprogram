package com.garment.recruit.security;

import com.garment.recruit.auth.JwtAuthenticationFilter;
import com.garment.recruit.auth.JwtService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.http.HttpMethod;

@Configuration
@Profile("!dev & !docker-dev")
public class ProductionSecurityConfig {
    @Bean
    SecurityFilterChain productionSecurity(HttpSecurity http, JwtService jwtService) throws Exception {
        return http.csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/actuator/health", "/api/v1/config/public", "/api/v1/pin/config", "/api/v1/wallet/packages").permitAll()
                        .requestMatchers("/admin/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/uploads/**").permitAll()
                        .requestMatchers("/api/v1/auth/**").permitAll()
                        .requestMatchers("/api/v1/wechat/**").permitAll()
                        .requestMatchers("/api/v1/admin/auth/login", "/api/v1/admin/auth/logout").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/categories", "/api/v1/categories/**", "/api/v1/sites", "/api/v1/sites/**", "/api/v1/filter-dictionaries").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/posts", "/api/v1/posts/**").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/posts", "/api/v1/uploads").authenticated()
                        .requestMatchers(HttpMethod.POST, "/api/v1/favorites", "/api/v1/reports", "/api/v1/appeals", "/api/v1/certifications").authenticated()
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/favorites/**").authenticated()
                        .requestMatchers("/api/v1/me", "/api/v1/me/**", "/api/v1/orders/**", "/api/v1/wallet/**", "/api/v1/merchant/**").authenticated()
                        .requestMatchers(HttpMethod.POST, "/api/v1/posts/*/renew").authenticated()
                        .requestMatchers("/api/v1/admin/**").hasAnyAuthority("ROLE_ADMIN", "ROLE_OPS")
                        .anyRequest().denyAll())
                .addFilterBefore(new JwtAuthenticationFilter(jwtService), UsernamePasswordAuthenticationFilter.class)
                .build();
    }
}
