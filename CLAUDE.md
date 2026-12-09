# notification

Spring Boot service that learns each client's email from `ClientChanged` and emails the client on `OrderAccepted`, `OrderRejected` and `ReportReady`. It consumes the SQS queue `notification`, keeps one DynamoDB table of recipients (key `clientId` + `channel`), sends through Amazon SES v2 and publishes nothing. There is no public API, only the Actuator health endpoint on port 8081.

## Build and test

- `./gradlew check` runs unit tests, integration tests (Testcontainers with Moto, so Docker is required), Spotless and the coverage gate.
- `./gradlew spotlessApply` fixes formatting.

## Run locally

Start the platform docker compose stack (emulator on http://127.0.0.1:5000), then `./gradlew bootRun --args='--spring.profiles.active=local'`. Configuration comes from `NOTIFICATION_*` environment variables with local defaults.

To see a sent email locally: `curl http://127.0.0.1:5000/moto-api/data.json` and look under `ses` -> `Message`.

## Notes

- Each notification event is handled as resolve the recipient, send, acknowledge; a failed send is not acknowledged and SQS redelivers; sending is not deduplicated, so a rare duplicate email is accepted.
- Adding a channel means a new channel implementation plus routing configuration, no handler change. Adding a language means adding a message bundle.
