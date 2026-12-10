package com.platform.notification.channel.email;

import static com.platform.notification.support.EmailFixtures.ADDRESS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.platform.notification.config.email.EmailProperties;
import com.platform.notification.config.email.EmailResilienceConfig;
import com.platform.notification.entities.recipient.Channel;
import com.platform.notification.entities.recipient.Recipient;
import com.platform.notification.service.notification.NotificationMessage;
import com.platform.notification.support.EmailFixtures;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.services.sesv2.SesV2Client;
import software.amazon.awssdk.services.sesv2.model.SendEmailRequest;
import software.amazon.awssdk.services.sesv2.model.SendEmailResponse;

@ExtendWith({MockitoExtension.class, OutputCaptureExtension.class})
class SesEmailChannelTest {

    private static final UUID CLIENT_ID = UUID.randomUUID();
    private static final Recipient RECIPIENT = new Recipient(CLIENT_ID, Channel.EMAIL, ADDRESS, "Acme");
    private static final NotificationMessage MESSAGE = new NotificationMessage("Subject line", "Body text");
    private static final SendEmailResponse SENT = SendEmailResponse.builder().messageId("message-1").build();
    private static final int MINIMUM_CALLS_BELOW_MAX_ATTEMPTS = EmailFixtures.MAX_ATTEMPTS - 1;

    private final EmailResilienceConfig resilience = new EmailResilienceConfig();

    @Mock
    private SesV2Client sesClient;

    private CircuitBreaker circuitBreaker;

    private SesEmailChannel channel;

    @BeforeEach
    void setUp() {
        channel = channelWith(EmailFixtures.properties(""));
    }

    @Test
    void channel_shouldReturnEmail_whenQueried() {
        assertThat(channel.channel()).isEqualTo(Channel.EMAIL);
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
    void send_shouldSucceed_whenRetryRecoversFromFailure() {
        when(sesClient.sendEmail(any(SendEmailRequest.class)))
                .thenThrow(EmailFixtures.throttled("request-1"))
                .thenReturn(SENT);

        channel.send(RECIPIENT, MESSAGE);

        verify(sesClient, times(2)).sendEmail(any(SendEmailRequest.class));
    }

    @Test
    void send_shouldRethrowLastFailure_whenRetriesExhausted() {
        when(sesClient.sendEmail(any(SendEmailRequest.class))).thenThrow(
                EmailFixtures.serverError("request-1"),
                EmailFixtures.serverError("request-2"),
                EmailFixtures.serverError("request-3"));

        assertThatThrownBy(() -> channel.send(RECIPIENT, MESSAGE))
                .isInstanceOf(EmailSendFailedException.class)
                .hasMessageContaining("request-3")
                .hasMessageContaining(CLIENT_ID.toString())
                .hasNoCause();
        verify(sesClient, times(EmailFixtures.MAX_ATTEMPTS)).sendEmail(any(SendEmailRequest.class));
    }

    @Test
    void send_shouldFailAfterRetries_whenClientFailurePersists() {
        when(sesClient.sendEmail(any(SendEmailRequest.class))).thenThrow(EmailFixtures.clientFailure());

        assertThatThrownBy(() -> channel.send(RECIPIENT, MESSAGE)).isInstanceOf(SdkClientException.class);

        verify(sesClient, times(EmailFixtures.MAX_ATTEMPTS)).sendEmail(any(SendEmailRequest.class));
    }

    @Test
    void send_shouldFailAfterOneCall_whenSesRejectsPermanently() {
        when(sesClient.sendEmail(any(SendEmailRequest.class))).thenThrow(EmailFixtures.rejected("request-1"));

        assertThatThrownBy(() -> channel.send(RECIPIENT, MESSAGE))
                .isInstanceOf(EmailSendFailedException.class)
                .hasMessageContaining("MessageRejectedException")
                .hasMessageContaining("400")
                .hasMessageNotContaining(ADDRESS)
                .hasNoCause();
        verify(sesClient).sendEmail(any(SendEmailRequest.class));
    }

    @Test
    void send_shouldKeepCircuitClosed_whenPermanentFailuresRepeat() {
        when(sesClient.sendEmail(any(SendEmailRequest.class))).thenThrow(EmailFixtures.rejected("request-1"));

        IntStream.range(0, EmailFixtures.SLIDING_WINDOW)
                .forEach(attempt -> assertThatThrownBy(() -> channel.send(RECIPIENT, MESSAGE))
                        .isInstanceOf(EmailSendFailedException.class));

        assertThat(circuitBreaker.getState()).isEqualTo(CircuitBreaker.State.CLOSED);
        verify(sesClient, times(EmailFixtures.SLIDING_WINDOW)).sendEmail(any(SendEmailRequest.class));
    }

    @Test
    void send_shouldNotExposeAddress_whenSesFailureMentionsIt(CapturedOutput output) {
        when(sesClient.sendEmail(any(SendEmailRequest.class))).thenThrow(EmailFixtures.serverError("request-1"));

        var thrown = catchThrowable(() -> channel.send(RECIPIENT, MESSAGE));

        assertThat(thrown).isInstanceOf(EmailSendFailedException.class);
        assertThat(thrown.getMessage()).doesNotContain(ADDRESS);
        assertThat(thrown.getCause()).isNull();
        assertThat(thrown.getSuppressed()).isEmpty();
        assertThat(output.getAll()).doesNotContain(ADDRESS);
    }

    @Test
    void send_shouldFailWithoutCallingSes_whenCircuitIsOpen() {
        circuitBreaker.transitionToOpenState();

        assertThatThrownBy(() -> channel.send(RECIPIENT, MESSAGE)).isInstanceOf(CallNotPermittedException.class);

        verifyNoInteractions(sesClient);
    }

    @Test
    void send_shouldStopRetrying_whenCircuitOpensDuringRetries() {
        when(sesClient.sendEmail(any(SendEmailRequest.class))).thenThrow(EmailFixtures.serverError("request-1"));
        var fastOpeningChannel = channelWith(EmailFixtures.properties("", MINIMUM_CALLS_BELOW_MAX_ATTEMPTS));

        assertThatThrownBy(() -> fastOpeningChannel.send(RECIPIENT, MESSAGE))
                .isInstanceOf(CallNotPermittedException.class);

        verify(sesClient, times(MINIMUM_CALLS_BELOW_MAX_ATTEMPTS)).sendEmail(any(SendEmailRequest.class));
        assertThat(circuitBreaker.getState()).isEqualTo(CircuitBreaker.State.OPEN);
    }

    private SesEmailChannel channelWith(EmailProperties properties) {
        circuitBreaker = resilience.emailCircuitBreaker(properties);
        return new SesEmailChannel(sesClient, properties, resilience.emailRetry(properties), circuitBreaker);
    }
}
