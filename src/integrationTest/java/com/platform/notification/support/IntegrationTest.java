package com.platform.notification.support;

import static org.awaitility.Awaitility.await;

import com.platform.notification.support.SentEmails.SentEmail;
import java.time.Duration;
import java.util.UUID;
import com.platform.notification.repositories.LoginLinkRepository;
import com.platform.notification.telegram.TelegramTokenWatcher;
import org.junit.jupiter.api.AfterEach;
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
    protected static final String ISSUER = "https://cognito-idp.us-east-1.amazonaws.com/us-east-1_example";
    protected static final String WEB_CLIENT_ID = "web-client";

    @Autowired
    protected MockMvcTester mvc;

    protected final MessageBus bus = MessageBus.instance();

    protected final AwsFixture aws = AwsFixture.instance();

    protected final SentEmails emails = SentEmails.instance();

    protected final FakeTelegram telegram = FakeTelegram.instance();

    protected final BotSecret botSecret = BotSecret.instance();

    @Autowired
    private TelegramTokenWatcher tokenWatcher;

    @Autowired
    private LoginLinkRepository loginLinks;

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
        registry.add("notification.aws.recipients-table", () -> AwsFixture.RECIPIENTS_TABLE);
        registry.add("notification.aws.telegram-codes-table", () -> AwsFixture.TELEGRAM_CODES_TABLE);
        registry.add("notification.aws.inbox-table", () -> AwsFixture.INBOX_TABLE);
        registry.add("spring.cloud.aws.sqs.listener.poll-timeout", () -> "1s");
        registry.add("notification.security.issuer-uri", () -> ISSUER);
        registry.add("notification.security.jwk-set-uri", () -> ISSUER + "/.well-known/jwks.json");
        registry.add("notification.security.client-id", () -> WEB_CLIENT_ID);
        registry.add("notification.telegram.secret-id", () -> BotSecret.SECRET_ID);
        registry.add("notification.telegram.api-base-url", () -> FakeTelegram.instance().baseUrl());
        registry.add("notification.telegram.token-refresh", () -> "PT1H");
        registry.add("notification.telegram.poll-timeout", () -> "1s");
        registry.add("notification.telegram.request-timeout", () -> "1s");
    }

    @BeforeEach
    void resetQueues() {
        bus.drainAll();
        awaitNotificationQueueDrained();
    }

    @AfterEach
    void turnTelegramOff() {
        botSecret.delete();
        tokenWatcher.refresh();
        telegram.reset();
    }

    protected void turnTelegramOn(String token) {
        botSecret.put(token);
        tokenWatcher.refresh();
    }

    protected Caller registerCaller() {
        var caller = new Caller(UUID.randomUUID(), UUID.randomUUID().toString());
        loginLinks.save(caller.subject(), caller.clientId());
        return caller;
    }

    protected void refreshBotToken() {
        tokenWatcher.refresh();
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
        aws.putRecipient(new AwsFixture.EmailRecipient(clientId, address, "Acme"));
    }
}
