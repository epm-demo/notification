package com.platform.notification.event;

import com.platform.notification.logging.LogEvent;
import com.platform.notification.service.exceptions.RecipientNotFoundException;
import io.awspring.cloud.sqs.annotation.SqsListener;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@ConditionalOnBooleanProperty("notification.consumer.enabled")
@RequiredArgsConstructor
public class EventQueueListener {

    private final EventRouter router;

    @SqsListener("${notification.aws.queue-name}")
    public void onMessage(String body) {
        try {
            router.route(body);
        } catch (UnprocessableEventException e) {
            logUnprocessable(e);
            throw e;
        } catch (RecipientNotFoundException e) {
            log.atWarn()
                    .addKeyValue("event", LogEvent.RECIPIENT_NOT_FOUND)
                    .addKeyValue("clientId", e.clientId())
                    .log("Recipient is not known yet and the message is left for redelivery");
            throw e;
        } catch (RuntimeException e) {
            log.atError()
                    .addKeyValue("event", LogEvent.QUEUE_MESSAGE_FAILED)
                    .setCause(e)
                    .log("Message failed and is left for redelivery");
            throw e;
        }
    }

    private void logUnprocessable(UnprocessableEventException e) {
        var entry = log.atError()
                .addKeyValue("event", LogEvent.QUEUE_MESSAGE_UNPROCESSABLE)
                .addKeyValue("reason", e.getMessage());
        if (e.getCause() != null) {
            entry = entry.setCause(e.getCause());
        }
        entry.log("Message cannot be processed and is left for the dead-letter queue");
    }
}
