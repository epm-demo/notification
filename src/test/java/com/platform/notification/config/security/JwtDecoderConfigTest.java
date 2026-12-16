package com.platform.notification.config.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;

class JwtDecoderConfigTest {

    private static final String ISSUER = "https://cognito-idp.eu-north-1.amazonaws.com/eu-north-1_example";
    private static final String WEB_CLIENT = "web-client";

    private final OAuth2TokenValidator<Jwt> validator = JwtDecoderConfig.webClientAccessTokenValidator(
            new SecurityProperties(ISSUER, ISSUER + "/.well-known/jwks.json", WEB_CLIENT));

    @Test
    void validate_shouldAccept_whenAccessTokenOfWebClient() {
        assertThat(validator.validate(token(ISSUER, "access", WEB_CLIENT)).hasErrors()).isFalse();
    }

    @Test
    void validate_shouldReject_whenTokenIssuedToAnotherClient() {
        assertThat(validator.validate(token(ISSUER, "access", "admin-client")).hasErrors()).isTrue();
    }

    @Test
    void validate_shouldReject_whenIdTokenPresented() {
        assertThat(validator.validate(token(ISSUER, "id", WEB_CLIENT)).hasErrors()).isTrue();
    }

    @Test
    void validate_shouldReject_whenIssuedByAnotherPool() {
        assertThat(validator.validate(token("https://issuer.example.com/other", "access", WEB_CLIENT)).hasErrors())
                .isTrue();
    }

    private static Jwt token(String issuer, String tokenUse, String clientId) {
        var now = Instant.now();
        return Jwt.withTokenValue("token")
                .header("alg", "RS256")
                .issuer(issuer)
                .subject("subject-1")
                .issuedAt(now.minusSeconds(10))
                .expiresAt(now.plusSeconds(300))
                .claims(claims -> claims.putAll(Map.of("token_use", tokenUse, "client_id", clientId)))
                .build();
    }
}
