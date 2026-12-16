package com.platform.notification.service.telegram;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Optional;
import java.util.random.RandomGenerator;
import java.util.regex.Pattern;

public final class EnrollmentCode {

    private static final String ALPHABET = "0123456789ABCDEFGHJKMNPQRSTVWXYZ";
    private static final int LENGTH = 8;
    private static final int GROUP = 4;
    private static final Pattern SEPARATORS = Pattern.compile("[\\s-]");
    private static final Pattern VALID = Pattern.compile("[" + ALPHABET + "]{" + LENGTH + "}");

    private final String value;

    private EnrollmentCode(String value) {
        this.value = value;
    }

    public static EnrollmentCode generate(RandomGenerator random) {
        var code = new StringBuilder(LENGTH);
        for (var position = 0; position < LENGTH; position++) {
            code.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
        }
        return new EnrollmentCode(code.toString());
    }

    public static Optional<EnrollmentCode> parse(String text) {
        var normalized = SEPARATORS.matcher(text)
                .replaceAll("")
                .toUpperCase(Locale.ROOT)
                .replace('O', '0')
                .replace('I', '1')
                .replace('L', '1');
        return VALID.matcher(normalized).matches() ? Optional.of(new EnrollmentCode(normalized)) : Optional.empty();
    }

    public String display() {
        return value.substring(0, GROUP) + "-" + value.substring(GROUP);
    }

    public String startParameter() {
        return value;
    }

    public String hash() {
        try {
            var digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.US_ASCII));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is required by every Java platform", e);
        }
    }

    @Override
    public String toString() {
        return "EnrollmentCode[redacted]";
    }
}
