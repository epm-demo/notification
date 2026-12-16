package com.platform.notification.support;

import java.util.List;
import org.springframework.boot.test.system.CapturedOutput;

public final class LogLines {

    private static final String ERROR_LEVEL = "\"level\":\"ERROR\"";

    private LogLines() {}

    public static List<String> withEvent(CapturedOutput output, String event) {
        return output.getAll().lines().filter(line -> line.contains("\"" + event + "\"")).toList();
    }

    public static List<String> atErrorLevel(CapturedOutput output) {
        return output.getAll().lines().filter(line -> line.contains(ERROR_LEVEL)).toList();
    }
}
