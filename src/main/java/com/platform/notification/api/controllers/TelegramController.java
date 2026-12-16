package com.platform.notification.api.controllers;

import com.platform.notification.api.TelegramApi;
import com.platform.notification.dto.EnrollmentDto;
import com.platform.notification.dto.TelegramStateDto;
import com.platform.notification.service.caller.CallerResolver;
import com.platform.notification.service.telegram.TelegramEnrollmentService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class TelegramController implements TelegramApi {

    private final CallerResolver callerResolver;
    private final TelegramEnrollmentService enrollmentService;

    @Override
    public ResponseEntity<TelegramStateDto> getTelegram() {
        return ResponseEntity.ok(enrollmentService.state(callerResolver.currentClientId()));
    }

    @Override
    public ResponseEntity<EnrollmentDto> enrollTelegram() {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(enrollmentService.enroll(callerResolver.currentClientId()));
    }

    @Override
    public ResponseEntity<Void> unlinkTelegram() {
        enrollmentService.unlink(callerResolver.currentClientId());
        return ResponseEntity.noContent().build();
    }
}
