package com.platform.notification.channel.email;

import static com.platform.notification.support.EmailFixtures.ADDRESS;
import static com.platform.notification.support.EmailFixtures.MAX_ATTEMPTS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.InstanceOfAssertFactories.STRING;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.platform.notification.config.email.EmailProperties;
import com.platform.notification.config.email.EmailResilienceConfig;
import com.platform.notification.entities.recipient.EmailContact;
import com.platform.notification.service.notification.NotificationMessage;
import com.platform.notification.service.payload.EventReference;
import com.platform.notification.support.EmailFixtures;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import java.util.List;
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
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.services.sesv2.SesV2Client;
import software.amazon.awssdk.services.sesv2.model.SendEmailRequest;
import software.amazon.awssdk.services.sesv2.model.SendEmailResponse;

@ExtendWith({MockitoExtension.class, OutputCaptureExtension.class})
class SesEmailChannelTest {

    private static final UUID CLIENT_ID = UUID.fromString("5d2b7e64-0c1f-4a8e-b3f9-7a6c2e9d1b40");
    private static final EmailContact CONTACT = new EmailContact(ADDRESS);
    private static final NotificationMessage MESSAGE = new NotificationMessage("Subject line", "Body text");
    private static final UUID EVENT_ID = UUID.fromString("8c4e2a1f-6b3d-4f5e-9a7c-1d2e3f4a5b6c");
    private static final EventReference EVENT = new EventReference(EVENT_ID, "OrderAccepted");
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

        channel.send(CLIENT_ID, CONTACT, MESSAGE, EVENT);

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

        channel.send(CLIENT_ID, CONTACT, MESSAGE, EVENT);

        verify(sesClient, times(2)).sendEmail(any(SendEmailRequest.class));
    }

    @Test
    void send_shouldLogNumberedAttemptWithEventId_whenEachSesCallIsRetried(CapturedOutput output) {
        when(sesClient.sendEmail(any(SendEmailRequest.class)))
                .thenThrow(EmailFixtures.throttled("request-1"))
                .thenThrow(EmailFixtures.serverError("request-2"))
                .thenReturn(SENT);

        channel.send(CLIENT_ID, CONTACT, MESSAGE, EVENT);

        assertThat(attemptLines(output))
                .hasSize(MAX_ATTEMPTS)
                .allSatisfy(line -> assertThat(line).contains(EVENT_ID.toString()).contains("OrderAccepted"))
                .satisfiesExactly(
                        line -> assertThat(line).contains("attempt=\"1\""),
                        line -> assertThat(line).contains("attempt=\"2\""),
                        line -> assertThat(line).contains("attempt=\"3\""));
    }

    @Test
    void send_shouldRestartAttemptCount_whenNextMessageIsSent(CapturedOutput output) {
        when(sesClient.sendEmail(any(SendEmailRequest.class))).thenReturn(SENT);

        channel.send(CLIENT_ID, CONTACT, MESSAGE, EVENT);
        channel.send(CLIENT_ID, CONTACT, MESSAGE, EVENT);

        assertThat(attemptLines(output)).hasSize(2)
                .allSatisfy(line -> assertThat(line).contains("attempt=\"1\""));
    }

    @Test
    void send_shouldLogAttemptWithoutAddress_whenSending(CapturedOutput output) {
        when(sesClient.sendEmail(any(SendEmailRequest.class))).thenReturn(SENT);

        channel.send(CLIENT_ID, CONTACT, MESSAGE, EVENT);

        assertThat(attemptLines(output)).singleElement(STRING)
                .contains(CLIENT_ID.toString())
                .doesNotContain(ADDRESS);
    }

    @ParameterizedTest
    @MethodSource("transientFailures")
    void send_shouldFailAfterMaxAttempts_whenFailureIsTransient(
            RuntimeException failure, Class<? extends RuntimeException> expectedFailure) {
        when(sesClient.sendEmail(any(SendEmailRequest.class))).thenThrow(failure);

        assertThatThrownBy(() -> channel.send(CLIENT_ID, CONTACT, MESSAGE, EVENT)).isInstanceOf(expectedFailure);

        verify(sesClient, times(MAX_ATTEMPTS)).sendEmail(any(SendEmailRequest.class));
    }

    @Test
    void send_shouldFailAfterOneCallWithoutExposingAddress_whenSesRejectsPermanently() {
        when(sesClient.sendEmail(any(SendEmailRequest.class))).thenThrow(EmailFixtures.rejected("request-1"));

        assertThatThrownBy(() -> channel.send(CLIENT_ID, CONTACT, MESSAGE, EVENT))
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
                .forEach(attempt -> catchThrowable(() -> channel.send(CLIENT_ID, CONTACT, MESSAGE, EVENT)));

        assertThatThrownBy(() -> channel.send(CLIENT_ID, CONTACT, MESSAGE, EVENT))
                .isInstanceOf(EmailSendFailedException.class);

        verify(sesClient, times(EmailFixtures.SLIDING_WINDOW + 1)).sendEmail(any(SendEmailRequest.class));
    }

    @Test
    void send_shouldStopRetrying_whenCircuitOpensDuringRetries() {
        when(sesClient.sendEmail(any(SendEmailRequest.class))).thenThrow(EmailFixtures.serverError("request-1"));
        var fastOpeningChannel = channelWith(EmailFixtures.properties("", MINIMUM_CALLS_BELOW_MAX_ATTEMPTS));

        assertThatThrownBy(() -> fastOpeningChannel.send(CLIENT_ID, CONTACT, MESSAGE, EVENT))
                .isInstanceOf(CallNotPermittedException.class);

        verify(sesClient, times(MINIMUM_CALLS_BELOW_MAX_ATTEMPTS)).sendEmail(any(SendEmailRequest.class));
    }

    @Test
    void send_shouldFailWithoutCallingSes_whenCircuitIsOpen() {
        when(sesClient.sendEmail(any(SendEmailRequest.class))).thenThrow(EmailFixtures.serverError("request-1"));
        var fastOpeningChannel = channelWith(EmailFixtures.properties("", MINIMUM_CALLS_BELOW_MAX_ATTEMPTS));
        catchThrowable(() -> fastOpeningChannel.send(CLIENT_ID, CONTACT, MESSAGE, EVENT));

        assertThatThrownBy(() -> fastOpeningChannel.send(CLIENT_ID, CONTACT, MESSAGE, EVENT))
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

    private static List<String> attemptLines(CapturedOutput output) {
        return output.getAll().lines().filter(line -> line.contains("EMAIL_SEND_ATTEMPT")).toList();
    }
}
