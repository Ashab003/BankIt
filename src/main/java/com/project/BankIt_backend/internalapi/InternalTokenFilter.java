package com.project.BankIt_backend.internalapi;

import com.project.BankIt_backend.assistant.AssistantTokenService;
import com.project.BankIt_backend.user.User;
import com.project.BankIt_backend.user.UserRepository;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;
import java.util.Optional;

//lets a request in only with the key of the AI service and a valid tool token.
//not a @Component, otherwise Spring Boot would run it for every other request too
class InternalTokenFilter extends OncePerRequestFilter {

    static final String SERVICE_KEY_HEADER = "X-Service-Key";
    static final String AUTHORITY = "ASSISTANT_TOOL";

    private final String serviceKey;
    private final AssistantTokenService tokenService;
    private final UserRepository userRepository;

    InternalTokenFilter(
            String serviceKey, AssistantTokenService tokenService, UserRepository userRepository) {
        this.serviceKey = serviceKey;
        this.tokenService = tokenService;
        this.userRepository = userRepository;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {

        if (hasServiceKey(request)) {
            //only this authority, so the token never gives the rights of a customer or an admin
            findUser(request).ifPresent(user -> SecurityContextHolder.getContext().setAuthentication(
                    new UsernamePasswordAuthenticationToken(
                            user, null, List.of(new SimpleGrantedAuthority(AUTHORITY)))));
        }

        filterChain.doFilter(request, response);
    }

    private boolean hasServiceKey(HttpServletRequest request) {

        String sent = request.getHeader(SERVICE_KEY_HEADER);

        //without a configured key nobody gets in
        if (sent == null || serviceKey == null || serviceKey.isBlank()) {
            return false;
        }

        //always takes the same time, so nobody can guess the key letter by letter
        return MessageDigest.isEqual(
                sent.getBytes(StandardCharsets.UTF_8), serviceKey.getBytes(StandardCharsets.UTF_8));
    }

    private Optional<User> findUser(HttpServletRequest request) {

        String header = request.getHeader("Authorization");

        if (header == null || !header.startsWith("Bearer ")) {
            return Optional.empty();
        }

        try {
            Long userId = tokenService.readToolToken(header.substring(7));

            //a user who was deleted a moment ago must not be readable any more
            return userRepository.findByUserId(userId)
                    .filter(user -> "ACTIVE".equalsIgnoreCase(user.getStatus()))
                    .filter(user -> user.getAuthorities().stream()
                            .anyMatch(authority -> "CUSTOMER".equals(authority.getAuthority())));

        } catch (JwtException | IllegalArgumentException ex) {
            return Optional.empty();
        }
    }
}
