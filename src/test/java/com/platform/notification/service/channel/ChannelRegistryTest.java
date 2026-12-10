package com.platform.notification.service.channel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.platform.notification.entities.recipient.Channel;
import com.platform.notification.service.exceptions.ChannelNotImplementedException;
import com.platform.notification.service.exceptions.DuplicateChannelException;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ChannelRegistryTest {

    @Mock
    private NotificationChannel emailChannel;

    @Mock
    private NotificationChannel otherEmailChannel;

    @Test
    void channelFor_shouldReturnImplementation_whenRegistered() {
        when(emailChannel.channel()).thenReturn(Channel.EMAIL);
        var registry = new ChannelRegistry(List.of(emailChannel));

        assertThat(registry.channelFor(Channel.EMAIL)).isSameAs(emailChannel);
    }

    @Test
    void channelFor_shouldThrowChannelNotImplemented_whenChannelNotRegistered() {
        var registry = new ChannelRegistry(List.of());

        assertThatThrownBy(() -> registry.channelFor(Channel.EMAIL))
                .isInstanceOf(ChannelNotImplementedException.class)
                .hasMessageContaining("EMAIL");
    }

    @Test
    void constructor_shouldFail_whenChannelHasTwoImplementations() {
        when(emailChannel.channel()).thenReturn(Channel.EMAIL);
        when(otherEmailChannel.channel()).thenReturn(Channel.EMAIL);
        var channels = List.of(emailChannel, otherEmailChannel);

        assertThatThrownBy(() -> new ChannelRegistry(channels))
                .isInstanceOf(DuplicateChannelException.class)
                .hasMessageContaining("EMAIL");
    }
}
