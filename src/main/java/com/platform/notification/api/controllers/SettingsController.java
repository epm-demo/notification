package com.platform.notification.api.controllers;

import com.platform.notification.api.SettingsApi;
import com.platform.notification.dto.ChannelOptionDto;
import com.platform.notification.dto.NotificationTypeOptionDto;
import com.platform.notification.dto.SettingsDto;
import com.platform.notification.dto.SettingsUpdateDto;
import com.platform.notification.service.caller.CallerResolver;
import com.platform.notification.service.settings.NotificationSettingsService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class SettingsController implements SettingsApi {

    private final CallerResolver callerResolver;
    private final NotificationSettingsService settingsService;

    @Override
    public ResponseEntity<List<NotificationTypeOptionDto>> listNotificationTypes() {
        callerResolver.currentClientId();
        return ResponseEntity.ok(settingsService.types());
    }

    @Override
    public ResponseEntity<List<ChannelOptionDto>> listChannels() {
        return ResponseEntity.ok(settingsService.channels(callerResolver.currentClientId()));
    }

    @Override
    public ResponseEntity<SettingsDto> getSettings() {
        return ResponseEntity.ok(settingsService.settings(callerResolver.currentClientId()));
    }

    @Override
    public ResponseEntity<SettingsDto> updateSettings(SettingsUpdateDto settingsUpdateDto) {
        return ResponseEntity.ok(settingsService.replace(callerResolver.currentClientId(), settingsUpdateDto));
    }
}
