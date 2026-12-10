package com.platform.notification.channel.email;

import static com.platform.notification.support.EmailFixtures.ADDRESS;
import static com.platform.notification.support.EmailFixtures.MAX_ATTEMPTS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.platform.notification.config.email.EmailProperties;
import com.platform.notification.config.email.EmailResilienceConfig;
import com.platform.notification.entities.recipient.Channel;
import com.platform.notification.entities.recipient.Recipient;
import com.platform.notification.service.notification.NotificationMessage;
import com.platform.notification.support.EmailFixtures;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import java.util.UUID;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.services.sesv2.SesV2Client;
import software.amazon.awssdk.services.sesv2.model.SendEmailRequest;
import software.amazon.awssdk.services.sesv2.model.SendEmailResponse;

@ExtendWith(MockitoExtension.class)
class SesEmailChannelTest {

    private static final UUID CLIENT_ID = UUID.fromString("5d2b7e64-0c1f-4a8e-b3f9-7a6c2e9d1b40");
    private static final Recipient RECIPIENT = new Recipient(CLIENT_ID, Channel.EMAIL, ADDRESS, "Acme");
    private static final NotificationMessage MESSAGE = new NotificationMessage("Subject line", "Body text");
    private static final SendEmailResponse SENT = SendEmailResponse.builder().messageId("message-1").build();
    private static final int MINIMUM_CALLS_BELOW_MAX_ATTEMPTS = MAX_ATTEMPTS - 1;

    private final EmailResilienceConfig resilience = new EmailResilienceConfig();

    @Mock
    private SesV2Client sesClient;

    private SesEmailChannel channel;

    @BeforeEach
    void setUp() {
        channel = channelWith(EmailFixtures.properties(""));
    }

    @Test
    void send_shouldSendSimpleEmailFromConfiguredSender_whenCalled() {
        when(sesClient.sendEmail(any(SendEmailRequest.class))).thenReturn(SENT);

        channel.send(RECIPIENT, MESSAGE);

        var captor = ArgumentCaptor.forClass(SendEmailRequest.class);
        verify(sesClient).sendEmail(captor.capture());
        var request = captor.getValue();
        assertThat(request.fromEmailAddress()).isEqualTo(EmailFixtures.SENDER);
        assertThat(request.destination().toAddresses()).containsExactly(ADDRESS);
        var simple = request.content().simple();
        assertThat(simple.subject().data()).isEqualTo("Subject line");
        assertThat(simple.subject().charset()).isEqualTo("UTF-8");
        assertThat(simple.body().text().data()).isEqualTo("Body text");
        assertThat(simple.body().text().charset()).isEqualTo("UTF-8");
        assertThat(simple.body().html()).isNull();
    }

    @Test
    void send_shouldSucceed_whenRetryRecoversFromTransientFailure() {
        when(sesClient.sendEmail(any(SendEmailRequest.class)))
                .thenThrow(EmailFixtures.throttled("request-1"))
                .thenReturn(SENT);

        channel.send(RECIPIENT, MESSAGE);

        verify(sesClient, times(2)).sendEmail(any(SendEmailRequest.class));
    }

    @ParameterizedTest
    @MethodSource("transientFailures")
    void send_shouldFailAfterMaxAttempts_whenFailureIsTransient(
            RuntimeException failure, Class<? extends RuntimeException> expectedFailure) {
        when(sesClient.sendEmail(any(SendEmailRequest.class))).thenThrow(failure);

        assertThatThrownBy(() -> channel.send(RECIPIENT, MESSAGE)).isInstanceOf(expectedFailure);

        verify(sesClient, times(MAX_ATTEMPTS)).sendEmail(any(SendEmailRequest.class));
    }

    @Test
    void send_shouldFailAfterOneCallWithoutExposingAddress_whenSesRejectsPermanently() {
        when(sesClient.sendEmail(any(SendEmailRequest.class))).thenThrow(EmailFixtures.rejected("request-1"));

        assertThatThrownBy(() -> channel.send(RECIPIENT, MESSAGE))
                .isInstanceOf(EmailSendFailedException.class)
                .hasMessageContaining("MessageRejectedException")
                .hasMessageContaining("400")
                .hasMessageContaining("request-1")
                .hasMessageContaining(CLIENT_ID.toString())
                .hasMessageNotContaining(ADDRESS)
                .hasNoCause()
                .satisfies(failure -> assertThat(failure.getSuppressed()).isEmpty());
        verify(sesClient).sendEmail(any(SendEmailRequest.class));
    }

    @Test
    void send_shouldStillCallSes_whenPermanentFailuresFillTheWindow() {
        when(sesClient.sendEmail(any(SendEmailRequest.class))).thenThrow(EmailFixtures.rejected("request-1"));
        IntStream.range(0, EmailFixtures.SLIDING_WINDOW)
                .forEach(attempt -> catchThrowable(() -> channel.send(RECIPIENT, MESSAGE)));

        assertThatThrownBy(() -> channel.send(RECIPIENT, MESSAGE)).isInstanceOf(EmailSendFailedException.class);

        verify(sesClient, times(EmailFixtures.SLIDING_WINDOW + 1)).sendEmail(any(SendEmailRequest.class));
    }

    @Test
    void send_shouldStopRetrying_whenCircuitOpensDuringRetries() {
        when(sesClient.sendEmail(any(SendEmailRequest.class))).thenThrow(EmailFixtures.serverError("request-1"));
        var fastOpeningChannel = channelWith(EmailFixtures.properties("", MINIMUM_CALLS_BELOW_MAX_ATTEMPTS));

        assertThatThrownBy(() -> fastOpeningChannel.send(RECIPIENT, MESSAGE))
                .isInstanceOf(CallNotPermittedException.class);

        verify(sesClient, times(MINIMUM_CALLS_BELOW_MAX_ATTEMPTS)).sendEmail(any(SendEmailRequest.class));
    }

    @Test
    void send_shouldFailWithoutCallingSes_whenCircuitIsOpen() {
        when(sesClient.sendEmail(any(SendEmailRequest.class))).thenThrow(EmailFixtures.serverError("request-1"));
        var fastOpeningChannel = channelWith(EmailFixtures.properties("", MINIMUM_CALLS_BELOW_MAX_ATTEMPTS));
        catchThrowable(() -> fastOpeningChannel.send(RECIPIENT, MESSAGE));

        assertThatThrownBy(() -> fastOpeningChannel.send(RECIPIENT, MESSAGE))
                .isInstanceOf(CallNotPermittedException.class);

        verify(sesClient, times(MINIMUM_CALLS_BELOW_MAX_ATTEMPTS)).sendEmail(any(SendEmailRequest.class));
    }

    private static Stream<Arguments> transientFailures() {
        return Stream.of(
                Arguments.of(Named.of("server error", EmailFixtures.serverError("request-1")),
                        EmailSendFailedException.class),
                Arguments.of(Named.of("throttling", EmailFixtures.throttled("request-1")),
                        EmailSendFailedException.class),
                Arguments.of(Named.of("client failure", EmailFixtures.clientFailure()), SdkClientException.class));
    }

    private SesEmailChannel channelWith(EmailProperties properties) {
        return new SesEmailChannel(sesClient, properties, resilience.emailRetry(properties),
                resilience.emailCircuitBreaker(properties));
    }
}
