# notification

Notification service: learns each client's name and email from `ClientChanged` events and tells the client when an order is accepted or rejected or a report is ready, by email or Telegram. It reads the SQS queue `notification`, keeps its data in DynamoDB, sends email through Amazon SES v2 and Telegram messages through the Bot API.

## Data

- `notification-recipients`, key `clientId`: one document per client with `name`, `subjectId`, `emailChannel {address}`, `telegramChannel {chatId, chatName, status, linkedAt}` and `preferences {KIND: CHANNEL}`. Each writer updates only its own attributes, so `ClientChanged`, the login link, the settings API and Telegram linking never overwrite each other, in any order. The sparse index `by-subject` resolves the API caller's login subject to a client. A client that has only a login link and no `ClientChanged` yet is not a recipient.
- `notification-telegram-codes`, key `codeHash`: one-time Telegram link codes, TTL attribute `expiresAt`. A code is consumed once; a used, expired or unknown code gets the invalid-code reply.
- `notification-inbox`, key `eventId`: handled events, TTL attribute `expiresAt`.

## Delivery

A notification goes only through the channel the client chose for its type; a type with no choice goes by email. There is no fallback to another channel. A failed send (no contact for the chosen channel, Telegram turned off, a blocked bot, a Telegram or SES error) is not acknowledged, so SQS redelivers the message after the visibility timeout (30 s) and moves it to the dead-letter queue after 10 receives. A Telegram chat that blocked the bot is marked `BLOCKED` and stops being offered as ready; while the preferred contact is `BLOCKED` the notification is skipped without calling Telegram or any other channel, and the message is acknowledged.

Delivery is at-least-once. Before a message is sent the event id is recorded in `notification-inbox`, so a redelivered event sends nothing twice. If the send fails the item is removed and the message is redelivered. A crash between the record and the send loses that notification. `notification.inbox.ttl` (default `P14D`) must outlast the queue retention and dead-letter redrive window.

Messages show the storefront order id (`sourceOrderId`) in the short form the web app uses, its last 8 characters, for accepted and rejected orders alike.

## API

`src/main/resources/openapi.yaml` describes the caller-facing API: notification types and channels, the stored channel per type (`GET`/`PUT /settings`, `409` when the chosen channel is not ready), and linking or unlinking a Telegram chat (`/telegram`, `/telegram/enroll`). `GET /settings` returns the stored choice even when that channel is no longer ready.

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

The tables are created by the platform `docker/init-bus.sh`. Sent emails are listed by `GET http://127.0.0.1:5000/moto-api/data.json`, under `ses.Message[]`.

## CI and deployment

- Pull requests into `develop`: lint, unit and integration tests, coverage gate, package.
- Merges into `develop`: the same checks, then the container image and the deployment to the single cloud environment (enabled once the AWS environment is provisioned).
- `main` is reserved for production: the build runs on every push, and the release is a manual "Run workflow" of Production from `main`. It needs a `production` environment with the `AWS_DEPLOY_ROLE_ARN`, `AWS_REGION`, `ECR_REPOSITORY`, `ECS_CLUSTER` and `ECS_SERVICE` variables. In this demo nothing is merged into `main` yet; the path is ready.
