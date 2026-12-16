package com.platform.notification.config.security;

import java.time.Duration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.web.client.RestTemplate;

@Configuration
@Profile("!local")
public class JwtDecoderConfig {

    private static final String TOKEN_USE_CLAIM = "token_use";
    private static final String ACCESS_TOKEN_USE = "access";
    private static final String CLIENT_ID_CLAIM = "client_id";
    private static final Duration JWK_SET_TIMEOUT = Duration.ofSeconds(5);

    @Bean
    public JwtDecoder jwtDecoder(SecurityProperties properties) {
        var decoder = NimbusJwtDecoder.withJwkSetUri(properties.jwkSetUri())
                .restOperations(jwkSetClient())
                .build();
        decoder.setJwtValidator(webClientAccessTokenValidator(properties));
        return decoder;
    }

    static OAuth2TokenValidator<Jwt> webClientAccessTokenValidator(SecurityProperties properties) {
        return new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefaultWithIssuer(properties.issuerUri()),
                claimEquals(TOKEN_USE_CLAIM, ACCESS_TOKEN_USE),
                claimEquals(CLIENT_ID_CLAIM, properties.clientId()));
    }

    private static RestTemplate jwkSetClient() {
        var requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(JWK_SET_TIMEOUT);
        requestFactory.setReadTimeout(JWK_SET_TIMEOUT);
        return new RestTemplate(requestFactory);
    }

    private static OAuth2TokenValidator<Jwt> claimEquals(String claim, String expected) {
        return new JwtClaimValidator<String>(claim, expected::equals);
    }
}
