package com.platform.notification.channel.email;

import com.platform.notification.config.email.EmailProperties;
import com.platform.notification.entities.recipient.Channel;
import com.platform.notification.entities.recipient.ChannelContact;
import com.platform.notification.entities.recipient.EmailContact;
import com.platform.notification.logging.LogEvent;
import com.platform.notification.service.channel.NotificationChannel;
import com.platform.notification.service.notification.NotificationMessage;
import com.platform.notification.service.payload.EventReference;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.retry.Retry;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.services.sesv2.SesV2Client;
import software.amazon.awssdk.services.sesv2.model.Content;
import software.amazon.awssdk.services.sesv2.model.SendEmailRequest;
import software.amazon.awssdk.services.sesv2.model.SesV2Exception;

@Slf4j
@Component
@RequiredArgsConstructor
public class SesEmailChannel implements NotificationChannel {

    private final SesV2Client sesClient;
    private final EmailProperties emailProperties;
    private final Retry emailRetry;
    private final CircuitBreaker emailCircuitBreaker;

    @Override
    public Channel channel() {
        return Channel.EMAIL;
    }

    @Override
    public void send(UUID clientId, ChannelContact contact, NotificationMessage message, EventReference event) {
        var request = toRequest(EmailContact.class.cast(contact), message);
        var attempts = new AtomicInteger();
        Runnable guardedSend = Retry.decorateRunnable(emailRetry,
                CircuitBreaker.decorateRunnable(emailCircuitBreaker, () -> {
                    logAttempt(clientId, event, attempts.incrementAndGet());
                    sesClient.sendEmail(request);
                }));
        try {
            guardedSend.run();
        } catch (SesV2Exception e) {
            throw new EmailSendFailedException(clientId, e);
        }
    }

    private void logAttempt(UUID clientId, EventReference event, int attempt) {
        log.atInfo()
                .addKeyValue("event", LogEvent.EMAIL_SEND_ATTEMPT)
                .addKeyValue("eventId", event.eventId())
                .addKeyValue("eventType", event.eventType())
                .addKeyValue("clientId", clientId)
                .addKeyValue("channel", channel())
                .addKeyValue("attempt", attempt)
                .log("Sending email");
    }

    private SendEmailRequest toRequest(EmailContact email, NotificationMessage message) {
        return SendEmailRequest.builder()
                .fromEmailAddress(emailProperties.sender())
                .destination(destination -> destination.toAddresses(email.address()))
                .content(content -> content.simple(simple -> simple
                        .subject(text(message.subject()))
                        .body(body -> body.text(text(message.body())))))
                .build();
    }

    private static Content text(String value) {
        return Content.builder().data(value).charset(StandardCharsets.UTF_8.name()).build();
    }
}
