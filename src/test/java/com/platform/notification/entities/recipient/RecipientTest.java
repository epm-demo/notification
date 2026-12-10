package com.platform.notification.entities.recipient;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class RecipientTest {

    @Test
    void toString_shouldOmitAddressAndName_whenPrinted() {
        var clientId = UUID.randomUUID();
        var recipient = new Recipient(clientId, Channel.EMAIL, "jane.doe@example.com", "Jane Doe Trading");

        var printed = recipient.toString();

        assertThat(printed)
                .contains(clientId.toString())
                .contains("EMAIL")
                .doesNotContain("jane.doe@example.com")
                .doesNotContain("Jane Doe Trading");
    }
}
