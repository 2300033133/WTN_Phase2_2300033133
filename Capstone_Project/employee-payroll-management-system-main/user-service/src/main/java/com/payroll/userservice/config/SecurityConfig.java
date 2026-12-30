package com.payroll.userservice.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;

@Configuration
public class SecurityConfig {

    @Bean
    InternalServiceAuthenticationFilter internalServiceAuthenticationFilter(
            @Value("${user-service.security.internal-token:}") String internalToken,
            @Value("${user-service.security.admin-token:}") String adminToken) {
        return new InternalServiceAuthenticationFilter(internalToken, adminToken);
    }

    @Bean
    SecurityFilterChain userServiceSecurity(
            HttpSecurity http,
            InternalServiceAuthenticationFilter internalServiceAuthenticationFilter) throws Exception {
        return http
                .csrf(csrf -> csrf.disable())
                .httpBasic(httpBasic -> httpBasic.disable())
                .formLogin(formLogin -> formLogin.disable())
                .logout(logout -> logout.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers("/actuator/health", "/actuator/health/**").permitAll()
                        .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                        .requestMatchers(HttpMethod.GET, "/internal/users/**").hasAuthority("ROLE_INTERNAL")
                        .requestMatchers(HttpMethod.POST, "/internal/users")
                        .hasAuthority("ROLE_USER_ADMIN")
                        .anyRequest().denyAll())
                .addFilterBefore(internalServiceAuthenticationFilter, AnonymousAuthenticationFilter.class)
                .build();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
