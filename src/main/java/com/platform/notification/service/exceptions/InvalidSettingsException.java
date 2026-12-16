package com.platform.notification.service.exceptions;

public class InvalidSettingsException extends CodedException {

    private InvalidSettingsException(String code, Object... arguments) {
        super(code, arguments);
    }

    public static InvalidSettingsException missingTypes(String types) {
        return new InvalidSettingsException("error.bad-request.missing-type", types);
    }

    public static InvalidSettingsException duplicateTypes(String types) {
        return new InvalidSettingsException("error.bad-request.duplicate-type", types);
    }
}
