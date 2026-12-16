package com.platform.notification.service.caller;

import com.platform.notification.repositories.LoginLinkRepository;
import com.platform.notification.service.exceptions.AmbiguousCallerException;
import com.platform.notification.service.exceptions.UnknownCallerException;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class CallerResolver {

    private final LoginLinkRepository loginLinkRepository;

    public UUID currentClientId() {
        var clientIds = loginLinkRepository.findClientIds(currentSubject());
        if (clientIds.isEmpty()) {
            throw new UnknownCallerException();
        }
        if (clientIds.size() > 1) {
            throw new AmbiguousCallerException();
        }
        return clientIds.getFirst();
    }

    private static String currentSubject() {
        return Optional.ofNullable(SecurityContextHolder.getContext().getAuthentication())
                .filter(JwtAuthenticationToken.class::isInstance)
                .map(JwtAuthenticationToken.class::cast)
                .map(authentication -> authentication.getToken().getSubject())
                .filter(subject -> !subject.isBlank())
                .orElseThrow(UnknownCallerException::new);
    }
}
