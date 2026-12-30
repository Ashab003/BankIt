package com.project.BankIt_backend.internalapi;

import com.project.BankIt_backend.assistant.AssistantTokenService;
import com.project.BankIt_backend.user.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

//separate rules for /internal/**. Everything else is still protected by SpringSecurity
@Configuration
public class InternalSecurityConfig {

    @Bean
    @Order(1) //checked before the normal rules, which match every path
    public SecurityFilterChain internalFilterChain(
            HttpSecurity http,
            @Value("${application.assistant.service-key:}") String serviceKey,
            AssistantTokenService tokenService,
            UserRepository userRepository) throws Exception {

        http
                .securityMatcher("/internal/**")
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session
                        .sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .anyRequest().hasAuthority(InternalTokenFilter.AUTHORITY))
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                .addFilterBefore(
                        new InternalTokenFilter(serviceKey, tokenService, userRepository),
                        UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}
