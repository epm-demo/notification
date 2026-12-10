package com.platform.notification.config.email;

import static org.assertj.core.api.Assertions.assertThat;

import com.platform.notification.support.EmailFixtures;
import java.net.URI;
import org.junit.jupiter.api.Test;

class EmailPropertiesTest {

    @Test
    void endpointOverride_shouldReturnUri_whenEndpointIsSet() {
        var properties = EmailFixtures.properties("http://localhost:4566");

        assertThat(properties.endpointOverride()).contains(URI.create("http://localhost:4566"));
    }

    @Test
    void endpointOverride_shouldBeEmpty_whenEndpointIsBlank() {
        var properties = EmailFixtures.properties(" ");

        assertThat(properties.endpointOverride()).isEmpty();
    }
}
