package com.platform.notification.service.payload;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.platform.notification.support.PayloadReading;
import org.junit.jupiter.api.Test;

class EventReferenceTest {

    @Test
    void constructor_shouldRejectWithMessage_whenEventIdIsNull() {
        assertThatThrownBy(() -> new EventReference(null, "OrderAccepted"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("eventId is required");
    }

    @Test
    void of_shouldCopyEventIdAndType_whenEnvelopeIsComplete() {
        var reference = EventReference.of(PayloadReading.envelope("OrderAccepted", "{}"));

        assertThat(reference).isEqualTo(new EventReference(PayloadReading.EVENT_ID, "OrderAccepted"));
    }
}
