package com.platform.notification.telegram;

import java.time.Duration;

record PollStep(boolean shouldContinue, Duration pause) {

    static PollStep stop() {
        return new PollStep(false, Duration.ZERO);
    }

    static PollStep continueAfter(Duration pause) {
        return new PollStep(true, pause);
    }
}
