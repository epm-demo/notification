package com.platform.notification.api.errors;

import com.platform.notification.service.exceptions.AmbiguousCallerException;
import com.platform.notification.service.exceptions.ChannelNotReadyException;
import com.platform.notification.service.exceptions.CodedException;
import com.platform.notification.service.exceptions.InvalidSettingsException;
import com.platform.notification.service.exceptions.TelegramUnavailableException;
import com.platform.notification.service.exceptions.UnknownCallerException;
import com.platform.notification.service.notification.NotificationTexts;
import java.net.URI;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
@RequiredArgsConstructor
public class ApiExceptionHandler {

    private static final String PROBLEM_TYPE_PREFIX = "urn:epm-demo:notification:problem:";
    private static final String INVALID_BODY_FIELD = "error.bad-request.invalid-body-field";
    private static final String UNREADABLE_BODY = "error.bad-request.unreadable-body";

    private final NotificationTexts texts;

    @ExceptionHandler({UnknownCallerException.class, AmbiguousCallerException.class})
    public ProblemDetail handleUnmappedCaller(CodedException exception) {
        return problem(HttpStatus.FORBIDDEN, exception.code(), exception.arguments());
    }

    @ExceptionHandler(ChannelNotReadyException.class)
    public ProblemDetail handleChannelNotReady(ChannelNotReadyException exception) {
        return problem(HttpStatus.CONFLICT, exception.code(), exception.arguments());
    }

    @ExceptionHandler(TelegramUnavailableException.class)
    public ProblemDetail handleTelegramUnavailable(TelegramUnavailableException exception) {
        return problem(HttpStatus.SERVICE_UNAVAILABLE, exception.code(), exception.arguments());
    }

    @ExceptionHandler(InvalidSettingsException.class)
    public ProblemDetail handleInvalidSettings(InvalidSettingsException exception) {
        return problem(HttpStatus.BAD_REQUEST, exception.code(), exception.arguments());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail handleInvalidBody(MethodArgumentNotValidException exception) {
        var fields = exception.getBindingResult()
                .getFieldErrors()
                .stream()
                .map(FieldError::getField)
                .distinct()
                .sorted()
                .collect(Collectors.joining(", "));
        return problem(HttpStatus.BAD_REQUEST, INVALID_BODY_FIELD, fields);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ProblemDetail handleUnreadableBody(HttpMessageNotReadableException exception) {
        return problem(HttpStatus.BAD_REQUEST, UNREADABLE_BODY);
    }

    private ProblemDetail problem(HttpStatus status, String code, Object... arguments) {
        var problem = ProblemDetail.forStatusAndDetail(status, texts.resolve(code, arguments));
        problem.setType(URI.create(PROBLEM_TYPE_PREFIX + code.substring(code.lastIndexOf('.') + 1)));
        return problem;
    }
}
