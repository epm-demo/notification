# notification

Notification service: learns each client's email from `ClientChanged` events and emails the client when an order is accepted or rejected or a report is ready. It reads the SQS queue `notification`, keeps recipients in DynamoDB and sends through Amazon SES v2.

## Build and test

Docker is required, the integration tests use Testcontainers with Moto.

    ./gradlew check
    ./gradlew spotlessApply

## Run locally

Start the platform docker compose stack (emulator on http://127.0.0.1:5000), then:

    ./gradlew bootRun --args='--spring.profiles.active=local'
