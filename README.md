# notification

Notification service: learns each client's email from `ClientChanged` events and emails the client when an order is accepted or rejected or a report is ready. It reads the SQS queue `notification`, keeps recipients in DynamoDB and sends through Amazon SES v2.

Each client has exactly one recipient record, written by `ClientChanged` (today an email address). A notification goes to that record through the channel it names. Emails show the storefront order id (`sourceOrderId`) in the short form the web app uses, its last 8 characters, for accepted and rejected orders alike.

Delivery is at-least-once. Before an email is sent the event id is recorded in the DynamoDB table as an inbox item (`clientId = event#<eventId>`, `channel = INBOX`, TTL attribute `expiresAt`), so a redelivered event sends no second email. If the send fails the item is removed and the message is redelivered. A crash between the record and the send loses that email. `notification.inbox.ttl` (default `P14D`) must outlast the queue retention and dead-letter redrive window, and TTL must be enabled on the table for attribute `expiresAt`.

## Build and test

Docker is required, the integration tests use Testcontainers with Moto.

    ./gradlew check
    ./gradlew spotlessApply

## Run locally

Start the platform docker compose stack (emulator on http://127.0.0.1:5000), then:

    ./gradlew bootRun --args='--spring.profiles.active=local'

`NOTIFICATION_AWS_ENDPOINT` points the service at the emulator (default `http://127.0.0.1:5000`). To publish a test event to the `events` topic:

    export AWS_ACCESS_KEY_ID=test AWS_SECRET_ACCESS_KEY=test AWS_DEFAULT_REGION=us-east-1
    TOPIC=$(aws --endpoint-url http://127.0.0.1:5000 sns list-topics --query "Topics[?ends_with(TopicArn, ':events')].TopicArn" --output text)
    aws --endpoint-url http://127.0.0.1:5000 sns publish --topic-arn "$TOPIC" \
      --message-attributes '{"eventType":{"DataType":"String","StringValue":"OrderRejected"}}' \
      --message '{"eventId":"0b9c5c1e-6f0a-4d7e-9a43-2f1d8f0f3a11","eventType":"OrderRejected","version":1,"occurredAt":"2026-12-07T09:15:30Z","payload":{"orderId":"8e1f3c52-4b7a-4d19-a6c0-3b5e9f2d7a18","sourceOrderId":"SF-1","clientId":"5d2b7e64-0c1f-4a8e-b3f9-7a6c2e9d1b40","reason":"Out of range"}}'

Publish a `ClientChanged` for the same `clientId` first. An event that arrives before its `ClientChanged` is retried after the queue's visibility timeout (about 30 s).

Sent emails are listed by `GET http://127.0.0.1:5000/moto-api/data.json`, under `ses.Message[]`.

## Delivery

- Pull requests into `develop`: lint, unit and integration tests, coverage gate, package.
- Merges into `develop`: the same checks, then the container image and the deployment to the single cloud environment (enabled once the AWS environment is provisioned). The service has no API, so there is no Swagger page.
- `main` is reserved for production: the build runs on every push, and the release is a manual "Run workflow" of Production from `main`. It needs a `production` environment with the `AWS_DEPLOY_ROLE_ARN`, `AWS_REGION`, `ECR_REPOSITORY`, `ECS_CLUSTER` and `ECS_SERVICE` variables. In this demo nothing is merged into `main` yet; the path is ready.
