package com.project.BankIt_backend.assistant;

import com.project.BankIt_backend.common.exception.AssistantUnavailableException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.interfaces.RSAPrivateCrtKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.RSAPublicKeySpec;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.UUID;

//creates the short-lived tokens for the AI service. They have nothing to do with the login token,
//which is signed with another key and is never given to the AI service
@Service
@Slf4j
public class AssistantTokenService {

    static final String ISSUER = "bankit-backend";
    static final String CHAT_AUDIENCE = "bankit-ai";
    static final String TOOL_AUDIENCE = "bankit-internal";
    static final String CONVERSATION_CLAIM = "conversation_id";

    //a bit longer than the AI service may take for one answer
    static final Duration LIFETIME = Duration.ofMinutes(2);

    private final RSAPrivateCrtKey privateKey;
    private final Clock clock;

    @Autowired
    public AssistantTokenService(@Value("${application.assistant.private-key:}") String privateKey) {
        this(privateKey, Clock.systemUTC());
    }

    AssistantTokenService(String privateKey, Clock clock) {
        this.privateKey = readKey(privateKey);
        this.clock = clock;
    }

    //userId must come from the logged in user, never from the request
    public AssistantTokens createTokens(long userId, UUID conversationId) {

        if (privateKey == null) {
            throw new AssistantUnavailableException("The assistant is not available right now");
        }

        return new AssistantTokens(
                createToken(CHAT_AUDIENCE, userId, conversationId),
                createToken(TOOL_AUDIENCE, userId, conversationId)
        );
    }

    //returns the user id of a token which the AI service sent back to us.
    //throws JwtException if it is changed, too old, or not a tool token
    public Long readToolToken(String token) {

        if (privateKey == null) {
            throw new JwtException("There is no key to check the token");
        }

        String subject = Jwts.parserBuilder()
                .setSigningKey(publicKeyOf(privateKey))
                .setClock(() -> Date.from(clock.instant()))
                .requireIssuer(ISSUER)
                .requireAudience(TOOL_AUDIENCE)
                .build()
                .parseClaimsJws(token)
                .getBody()
                .getSubject();

        return Long.valueOf(subject);
    }

    //the private key contains the numbers of its public key, so only one key has to be configured
    private static PublicKey publicKeyOf(RSAPrivateCrtKey key) {
        try {
            return KeyFactory.getInstance("RSA").generatePublic(
                    new RSAPublicKeySpec(key.getModulus(), key.getPublicExponent()));
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Could not create the public key", ex);
        }
    }

    private String createToken(String audience, long userId, UUID conversationId) {

        Instant now = clock.instant();

        return Jwts.builder()
                .setIssuer(ISSUER)
                .setAudience(audience)
                .setSubject(String.valueOf(userId))
                .claim(CONVERSATION_CLAIM, conversationId.toString())
                .setId(UUID.randomUUID().toString())
                .setIssuedAt(Date.from(now))
                .setExpiration(Date.from(now.plus(LIFETIME)))
                .signWith(privateKey, SignatureAlgorithm.RS256)
                .compact();
    }

    //a missing or wrong key only turns the assistant off, the bank must start anyway
    private static RSAPrivateCrtKey readKey(String base64Key) {

        if (base64Key == null || base64Key.isBlank()) {
            log.warn("ASSISTANT_PRIVATE_KEY is not set, the AI assistant is turned off");
            return null;
        }

        try {
            byte[] bytes = Base64.getDecoder().decode(base64Key.trim());
            return (RSAPrivateCrtKey) KeyFactory.getInstance("RSA")
                    .generatePrivate(new PKCS8EncodedKeySpec(bytes));
        } catch (IllegalArgumentException | GeneralSecurityException | ClassCastException ex) {
            //without the exception, its message could contain a part of the key
            log.error("ASSISTANT_PRIVATE_KEY is not a valid RSA key, the AI assistant is turned off");
            return null;
        }
    }
}
