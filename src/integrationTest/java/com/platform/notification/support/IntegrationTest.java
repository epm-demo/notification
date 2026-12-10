package com.platform.notification.support;

import static org.awaitility.Awaitility.await;

import com.platform.notification.support.SentEmails.SentEmail;
import java.time.Duration;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

@SpringBootTest
@AutoConfigureMockMvc
public abstract class IntegrationTest {

    protected static final Duration DELIVERY_TIMEOUT = Duration.ofSeconds(20);
    protected static final Duration QUEUE_SETTLE_TIMEOUT = Duration.ofSeconds(10);
    protected static final Duration POLL_INTERVAL = Duration.ofMillis(200);

    @Autowired
    protected MockMvcTester mvc;

    protected final MessageBus bus = MessageBus.instance();

    protected final AwsFixture aws = AwsFixture.instance();

    protected final SentEmails emails = SentEmails.instance();

    @DynamicPropertySource
    static void containerProperties(DynamicPropertyRegistry registry) {
        MessageBus.instance();
        AwsFixture.instance();
        registry.add("spring.cloud.aws.endpoint", TestContainers::motoEndpoint);
        registry.add("spring.cloud.aws.dynamodb.endpoint", TestContainers::motoEndpoint);
        registry.add("spring.cloud.aws.region.static", () -> TestContainers.AWS_REGION);
        registry.add("spring.cloud.aws.dynamodb.region", () -> TestContainers.AWS_REGION);
        registry.add("spring.cloud.aws.credentials.access-key", () -> TestContainers.AWS_ACCESS_KEY);
        registry.add("spring.cloud.aws.credentials.secret-key", () -> TestContainers.AWS_SECRET_KEY);
        registry.add("notification.aws.queue-name", () -> MessageBus.NOTIFICATION_QUEUE);
        registry.add("notification.aws.table-name", () -> AwsFixture.TABLE_NAME);
        registry.add("spring.cloud.aws.sqs.listener.poll-timeout", () -> "1s");
    }

    @BeforeEach
    void resetQueues() {
        bus.drainAll();
        awaitNotificationQueueDrained();
    }

    protected void awaitNotificationQueueDrained() {
        await().atMost(QUEUE_SETTLE_TIMEOUT)
                .pollInterval(POLL_INTERVAL)
                .until(() -> bus.isDrained(MessageBus.NOTIFICATION_QUEUE));
    }

    protected SentEmail awaitEmailTo(String address) {
        return await().atMost(DELIVERY_TIMEOUT)
                .pollInterval(POLL_INTERVAL)
                .until(() -> emails.sentTo(address), sent -> !sent.isEmpty())
                .getFirst();
    }

    protected void putEmailRecipient(String clientId, String address) {
        aws.putRecipient(new AwsFixture.Recipient(clientId, "EMAIL", address, "Acme"));
    }
}
