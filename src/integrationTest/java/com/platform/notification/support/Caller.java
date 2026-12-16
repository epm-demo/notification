package com.platform.notification.support;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

import java.util.UUID;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

public record Caller(UUID clientId, String subject) {

    public RequestPostProcessor token() {
        return jwt().jwt(claims -> claims.subject(subject));
    }
}
