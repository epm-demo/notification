package com.platform.notification.entities.recipient;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class RecipientTest {

    private static final UUID CLIENT_ID = UUID.fromString("5d2b7e64-0c1f-4a8e-b3f9-7a6c2e9d1b40");

    @Test
    void toString_shouldOmitAddressAndName_whenPrinted() {
        var recipient = new Recipient(CLIENT_ID, Channel.EMAIL, "jane.doe@example.com", "Jane Doe Trading");

        var printed = recipient.toString();

        assertThat(printed)
                .contains(CLIENT_ID.toString())
                .contains("EMAIL")
                .doesNotContain("jane.doe@example.com")
                .doesNotContain("Jane Doe Trading");
    }
}
