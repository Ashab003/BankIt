package com.project.BankIt_backend.assistant;

import com.project.BankIt_backend.common.exception.AssistantUnavailableException;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.Jws;
import io.jsonwebtoken.JwtBuilder;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import io.jsonwebtoken.security.SignatureException;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PublicKey;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

//needs no database, Redis or Kafka
class AssistantTokenServiceTest {

    private static final UUID CONVERSATION = UUID.randomUUID();
    private static KeyPair keys;
    private static KeyPair otherKeys;

    @BeforeAll
    static void createKeys() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        keys = generator.generateKeyPair();
        otherKeys = generator.generateKeyPair();
    }

    private static AssistantTokenService serviceAt(Instant time) {
        String key = Base64.getEncoder().encodeToString(keys.getPrivate().getEncoded());
        return new AssistantTokenService(key, Clock.fixed(time, ZoneOffset.UTC));
    }

    private static Jws<Claims> read(String token, PublicKey key) {
        return Jwts.parserBuilder().setSigningKey(key).build().parseClaimsJws(token);
    }

    @Test
    void tokenSaysWhoIsAskingInWhichConversation() {
        String token = serviceAt(Instant.now()).createTokens(42, CONVERSATION).chatToken();

        Jws<Claims> jws = read(token, keys.getPublic());

        assertThat(jws.getHeader().getAlgorithm()).isEqualTo("RS256");
        assertThat(jws.getBody().getIssuer()).isEqualTo("bankit-backend");
        assertThat(jws.getBody().getSubject()).isEqualTo("42");
        assertThat(jws.getBody().get("conversation_id")).isEqualTo(CONVERSATION.toString());
        assertThat(Duration.between(
                jws.getBody().getIssuedAt().toInstant(),
                jws.getBody().getExpiration().toInstant()
        )).isEqualTo(Duration.ofMinutes(2));
    }

    @Test
    void theTwoTokensAreForDifferentReceivers() {
        AssistantTokens tokens = serviceAt(Instant.now()).createTokens(42, CONVERSATION);

        assertThat(read(tokens.chatToken(), keys.getPublic()).getBody().getAudience()).isEqualTo("bankit-ai");
        assertThat(read(tokens.toolToken(), keys.getPublic()).getBody().getAudience()).isEqualTo("bankit-internal");
    }

    @Test
    void tokenIsUselessAfterTwoMinutes() {
        String token = serviceAt(Instant.now().minusSeconds(121)).createTokens(42, CONVERSATION).chatToken();

        assertThatThrownBy(() -> read(token, keys.getPublic())).isInstanceOf(ExpiredJwtException.class);
    }

    @Test
    void anotherKeyDoesNotFit() {
        String token = serviceAt(Instant.now()).createTokens(42, CONVERSATION).chatToken();

        assertThatThrownBy(() -> read(token, otherKeys.getPublic())).isInstanceOf(SignatureException.class);
    }

    @Test
    void onlyTheToolTokenCanBeReadBack() {
        AssistantTokenService service = serviceAt(Instant.now());
        AssistantTokens tokens = service.createTokens(42, CONVERSATION);

        assertThat(service.readToolToken(tokens.toolToken())).isEqualTo(42);
        assertThatThrownBy(() -> service.readToolToken(tokens.chatToken())).isInstanceOf(JwtException.class);
    }

    @Test
    void oldOrChangedToolTokensAreRefused() {
        Instant now = Instant.now();
        String old = serviceAt(now.minusSeconds(121)).createTokens(42, CONVERSATION).toolToken();
        String[] mine = serviceAt(now).createTokens(42, CONVERSATION).toolToken().split("\\.");
        String[] other = serviceAt(now).createTokens(43, CONVERSATION).toolToken().split("\\.");

        assertThatThrownBy(() -> serviceAt(now).readToolToken(old)).isInstanceOf(JwtException.class);
        assertThatThrownBy(() -> serviceAt(now).readToolToken(mine[0] + "." + other[1] + "." + mine[2]))
                .isInstanceOf(JwtException.class);
    }

    //someone could try to use the public key as if it was a shared secret, or leave out the signature
    @Test
    void aTokenWithAnotherAlgorithmIsRefused() {
        JwtBuilder claims = Jwts.builder().setIssuer("bankit-backend").setAudience("bankit-internal")
                .setSubject("42").setExpiration(Date.from(Instant.now().plusSeconds(60)));
        String unsigned = claims.compact();
        String shared = claims.signWith(
                Keys.hmacShaKeyFor(keys.getPublic().getEncoded()), SignatureAlgorithm.HS256).compact();

        for (String token : List.of(unsigned, shared)) {
            assertThatThrownBy(() -> serviceAt(Instant.now()).readToolToken(token))
                    .isInstanceOfAny(JwtException.class, IllegalArgumentException.class);
        }
    }

    //the bank must start without the assistant
    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "not a key", "bm90IGEga2V5"})
    void missingOrWrongKeyOnlyTurnsTheAssistantOff(String key) {
        AssistantTokenService service = new AssistantTokenService(key);

        assertThatThrownBy(() -> service.createTokens(42, CONVERSATION))
                .isInstanceOf(AssistantUnavailableException.class);
    }

    @Test
    void tokensAreNotPrinted() {
        AssistantTokens tokens = serviceAt(Instant.now()).createTokens(42, CONVERSATION);

        assertThat(tokens.toString()).doesNotContain(tokens.chatToken(), tokens.toolToken());
    }
}
