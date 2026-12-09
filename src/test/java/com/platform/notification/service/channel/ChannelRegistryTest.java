package com.platform.notification.service.channel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.platform.notification.config.NotificationProperties;
import com.platform.notification.domain.recipient.Channel;
import com.platform.notification.support.NotificationFixtures;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ChannelRegistryTest {

    private final NotificationProperties emailRouting = NotificationFixtures.everyKindRoutedTo(List.of(Channel.EMAIL));

    @Mock
    private NotificationChannel emailChannel;

    @Mock
    private NotificationChannel otherEmailChannel;

    @Test
    void channelFor_shouldReturnImplementation_whenRegistered() {
        when(emailChannel.channel()).thenReturn(Channel.EMAIL);
        var registry = new ChannelRegistry(List.of(emailChannel), emailRouting);

        assertThat(registry.channelFor(Channel.EMAIL)).isSameAs(emailChannel);
    }

    @Test
    void channelFor_shouldThrowChannelNotImplemented_whenChannelNotRegistered() {
        var registry = new ChannelRegistry(List.of(), new NotificationProperties(Map.of(), Locale.ENGLISH));

        assertThatThrownBy(() -> registry.channelFor(Channel.EMAIL))
                .isInstanceOf(ChannelNotImplementedException.class)
                .hasMessageContaining("EMAIL");
    }

    @Test
    void constructor_shouldFail_whenRoutedChannelHasNoImplementation() {
        List<NotificationChannel> noChannels = List.of();

        assertThatThrownBy(() -> new ChannelRegistry(noChannels, emailRouting))
                .isInstanceOf(ChannelNotImplementedException.class)
                .hasMessageContaining("EMAIL");
    }

    @Test
    void constructor_shouldFail_whenChannelHasTwoImplementations() {
        when(emailChannel.channel()).thenReturn(Channel.EMAIL);
        when(otherEmailChannel.channel()).thenReturn(Channel.EMAIL);
        var channels = List.of(emailChannel, otherEmailChannel);

        assertThatThrownBy(() -> new ChannelRegistry(channels, emailRouting))
                .isInstanceOf(DuplicateChannelException.class)
                .hasMessageContaining("EMAIL");
    }
}
