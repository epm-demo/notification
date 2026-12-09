package com.platform.notification.support;

import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.sns.SnsClient;
import software.amazon.awssdk.services.sns.model.MessageAttributeValue;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.QueueAttributeName;

public final class MessageBus {

    public static final String TOPIC_NAME = "events";
    public static final String NOTIFICATION_QUEUE = "notification";
    public static final String NOTIFICATION_DLQ = "notification-dlq";
    public static final String EVENT_TYPE_ATTRIBUTE = "eventType";

    private static final List<String> EVENT_TYPES = List.of("ClientChanged", "OrderAccepted", "OrderRejected",
            "ReportReady");
    private static final String MAX_RECEIVE_COUNT = "10";
    private static final String VISIBILITY_TIMEOUT_SECONDS = "2";

    private static final MessageBus INSTANCE = new MessageBus();

    private final SnsClient snsClient;
    private final SqsClient sqsClient;
    private final String topicArn;
    private final String queueUrl;
    private final String deadLetterQueueUrl;

    private MessageBus() {
        var endpoint = URI.create(TestContainers.motoEndpoint());
        var credentials = StaticCredentialsProvider.create(
                AwsBasicCredentials.create(TestContainers.AWS_ACCESS_KEY, TestContainers.AWS_SECRET_KEY));
        var region = Region.of(TestContainers.AWS_REGION);
        snsClient = SnsClient.builder()
                .endpointOverride(endpoint)
                .region(region)
                .credentialsProvider(credentials)
                .build();
        sqsClient = SqsClient.builder()
                .endpointOverride(endpoint)
                .region(region)
                .credentialsProvider(credentials)
                .build();
        topicArn = snsClient.createTopic(request -> request.name(TOPIC_NAME)).topicArn();
        deadLetterQueueUrl = sqsClient.createQueue(request -> request.queueName(NOTIFICATION_DLQ)).queueUrl();
        queueUrl = createMainQueue();
        subscribeMainQueue();
    }

    public static MessageBus instance() {
        return INSTANCE;
    }

    public String topicArn() {
        return topicArn;
    }

    public void publish(String eventType, String body) {
        var attribute = MessageAttributeValue.builder()
                .dataType("String")
                .stringValue(eventType)
                .build();
        snsClient.publish(request -> request
                .topicArn(topicArn)
                .message(body)
                .messageAttributes(Map.of(EVENT_TYPE_ATTRIBUTE, attribute)));
    }

    public int queueDepth() {
        return depth(queueUrl);
    }

    public int deadLetterQueueDepth() {
        return depth(deadLetterQueueUrl);
    }

    private int depth(String url) {
        var attributes = sqsClient.getQueueAttributes(request -> request
                .queueUrl(url)
                .attributeNames(QueueAttributeName.APPROXIMATE_NUMBER_OF_MESSAGES,
                        QueueAttributeName.APPROXIMATE_NUMBER_OF_MESSAGES_NOT_VISIBLE))
                .attributes();
        return Integer.parseInt(attributes.get(QueueAttributeName.APPROXIMATE_NUMBER_OF_MESSAGES))
                + Integer.parseInt(attributes.get(QueueAttributeName.APPROXIMATE_NUMBER_OF_MESSAGES_NOT_VISIBLE));
    }

    private String createMainQueue() {
        var redrivePolicy = "{\"deadLetterTargetArn\":\"%s\",\"maxReceiveCount\":\"%s\"}"
                .formatted(queueArn(deadLetterQueueUrl), MAX_RECEIVE_COUNT);
        return sqsClient.createQueue(request -> request
                .queueName(NOTIFICATION_QUEUE)
                .attributes(Map.of(
                        QueueAttributeName.REDRIVE_POLICY, redrivePolicy,
                        QueueAttributeName.VISIBILITY_TIMEOUT, VISIBILITY_TIMEOUT_SECONDS)))
                .queueUrl();
    }

    private void subscribeMainQueue() {
        snsClient.subscribe(request -> request
                .topicArn(topicArn)
                .protocol("sqs")
                .endpoint(queueArn(queueUrl))
                .attributes(Map.of(
                        "RawMessageDelivery", "true",
                        "FilterPolicy", filterPolicy())));
    }

    private String queueArn(String url) {
        return sqsClient.getQueueAttributes(request -> request
                .queueUrl(url)
                .attributeNames(QueueAttributeName.QUEUE_ARN))
                .attributes()
                .get(QueueAttributeName.QUEUE_ARN);
    }

    private static String filterPolicy() {
        var quotedTypes = EVENT_TYPES.stream()
                .map(type -> "\"" + type + "\"")
                .collect(Collectors.joining(","));
        return "{\"" + EVENT_TYPE_ATTRIBUTE + "\":[" + quotedTypes + "]}";
    }
}
