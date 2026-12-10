package com.platform.notification.channel.email;

import com.platform.notification.config.email.EmailProperties;
import com.platform.notification.entities.recipient.Channel;
import com.platform.notification.entities.recipient.Recipient;
import com.platform.notification.service.channel.NotificationChannel;
import com.platform.notification.service.notification.NotificationMessage;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.retry.Retry;
import java.nio.charset.StandardCharsets;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.services.sesv2.SesV2Client;
import software.amazon.awssdk.services.sesv2.model.Content;
import software.amazon.awssdk.services.sesv2.model.SendEmailRequest;
import software.amazon.awssdk.services.sesv2.model.SesV2Exception;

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
    public void send(Recipient recipient, NotificationMessage message) {
        var request = toRequest(recipient, message);
        Runnable guardedSend = Retry.decorateRunnable(emailRetry,
                CircuitBreaker.decorateRunnable(emailCircuitBreaker, () -> sesClient.sendEmail(request)));
        try {
            guardedSend.run();
        } catch (SesV2Exception e) {
            throw new EmailSendFailedException(recipient.clientId(), e);
        }
    }

    private SendEmailRequest toRequest(Recipient recipient, NotificationMessage message) {
        return SendEmailRequest.builder()
                .fromEmailAddress(emailProperties.sender())
                .destination(destination -> destination.toAddresses(recipient.address()))
                .content(content -> content.simple(simple -> simple
                        .subject(text(message.subject()))
                        .body(body -> body.text(text(message.body())))))
                .build();
    }

    private static Content text(String value) {
        return Content.builder().data(value).charset(StandardCharsets.UTF_8.name()).build();
    }
}
