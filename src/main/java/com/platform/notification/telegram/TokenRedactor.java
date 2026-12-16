package com.platform.notification.telegram;

import java.util.Objects;
import java.util.regex.Pattern;

public final class TokenRedactor {

    private static final String REDACTED = "<redacted>";
    private static final Pattern BOT_PATH = Pattern.compile("/bot[^/\\s?#]*");
    private static final Pattern TOKEN_SHAPE = Pattern.compile("\\d{3,}:[A-Za-z0-9_-]{6,}");

    private TokenRedactor() {}

    public static String redact(String text) {
        var withoutPaths = BOT_PATH.matcher(Objects.toString(text, "")).replaceAll("/bot" + REDACTED);
        return TOKEN_SHAPE.matcher(withoutPaths).replaceAll(REDACTED);
    }
}
