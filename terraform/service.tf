locals {
  service_name   = "epm-demo-notification"
  container_name = "notification"
  container_port = 8081
  context_path   = "/notification"
  jwt_issuer     = local.foundation["cognito/customers/issuer"]
  health_check   = "bash -c 'exec 3<>/dev/tcp/127.0.0.1/${local.container_port} && printf \"GET ${local.context_path}/actuator/health HTTP/1.0\\r\\n\\r\\n\" >&3 && grep -q UP <&3'"

  environment = {
    NOTIFICATION_AWS_ENDPOINT           = ""
    NOTIFICATION_AWS_REGION             = data.aws_region.current.region
    NOTIFICATION_AWS_ACCESS_KEY_ID      = ""
    NOTIFICATION_AWS_SECRET_ACCESS_KEY  = ""
    NOTIFICATION_QUEUE_NAME             = aws_sqs_queue.events.name
    NOTIFICATION_RECIPIENTS_TABLE       = aws_dynamodb_table.recipients.name
    NOTIFICATION_TELEGRAM_CODES_TABLE   = aws_dynamodb_table.telegram_codes.name
    NOTIFICATION_INBOX_TABLE            = aws_dynamodb_table.inbox.name
    NOTIFICATION_EMAIL_SENDER           = data.aws_sesv2_email_identity.sender.email_identity
    NOTIFICATION_INBOX_TTL              = "P14D"
    NOTIFICATION_TRACING_EXPORT_ENABLED = "true"
    NOTIFICATION_TRACING_OTLP_ENDPOINT  = local.collector_otlp_traces_url
    SERVER_SERVLET_CONTEXT_PATH         = local.context_path
    NOTIFICATION_JWT_ISSUER_URI         = local.jwt_issuer
    NOTIFICATION_JWT_JWK_SET_URI        = "${local.jwt_issuer}/.well-known/jwks.json"
    NOTIFICATION_JWT_CLIENT_ID          = local.web_client_id
    NOTIFICATION_TELEGRAM_SECRET_ID     = local.telegram_secret_name
    JAVA_TOOL_OPTIONS                   = "-XX:MaxRAMPercentage=60"
  }
}

resource "aws_cloudwatch_log_group" "service" {
  name              = "/ecs/${local.service_name}"
  retention_in_days = 7
}

resource "aws_ssm_parameter" "image_tag" {
  name           = "/epm-demo/notification/image-tag"
  description    = "Image tag the notification service runs. Terraform creates it; deploy.yml owns the value."
  type           = "String"
  insecure_value = var.initial_image_tag

  lifecycle {
    ignore_changes = [insecure_value]
  }
}

resource "aws_ecs_task_definition" "service" {
  family                   = local.service_name
  requires_compatibilities = ["FARGATE"]
  network_mode             = "awsvpc"
  cpu                      = "256"
  memory                   = "1024"
  execution_role_arn       = aws_iam_role.execution.arn
  task_role_arn            = aws_iam_role.task.arn
  track_latest             = true

  runtime_platform {
    operating_system_family = "LINUX"
    cpu_architecture        = "X86_64"
  }

  container_definitions = jsonencode([{
    name         = local.container_name
    image        = "${data.aws_ecr_repository.service.repository_url}:${aws_ssm_parameter.image_tag.insecure_value}"
    essential    = true
    stopTimeout  = 30
    portMappings = [{ containerPort = local.container_port, hostPort = local.container_port, protocol = "tcp" }]
    environment  = [for name, value in local.environment : { name = name, value = value }]
    healthCheck = {
      command     = ["CMD-SHELL", local.health_check]
      interval    = 30
      timeout     = 5
      retries     = 3
      startPeriod = 300
    }
    logConfiguration = {
      logDriver = "awslogs"
      options = {
        awslogs-group         = aws_cloudwatch_log_group.service.name
        awslogs-region        = data.aws_region.current.region
        awslogs-stream-prefix = "ecs"
      }
    }
  }, local.collector_container])
}

resource "aws_ecs_service" "service" {
  name                               = local.service_name
  cluster                            = local.foundation["ecs/cluster-arn"]
  task_definition                    = aws_ecs_task_definition.service.arn
  desired_count                      = 1
  deployment_minimum_healthy_percent = 100
  deployment_maximum_percent         = 200
  health_check_grace_period_seconds  = 300
  wait_for_steady_state              = false

  capacity_provider_strategy {
    capacity_provider = "FARGATE_SPOT"
    weight            = 1
  }

  network_configuration {
    subnets          = split(",", local.foundation["subnets/public"])
    security_groups  = [local.foundation["sg/notification-task"]]
    assign_public_ip = true
  }

  load_balancer {
    target_group_arn = aws_lb_target_group.service.arn
    container_name   = local.container_name
    container_port   = local.container_port
  }

  deployment_circuit_breaker {
    enable   = true
    rollback = true
  }

  depends_on = [
    aws_lb_listener_rule.service,
    aws_iam_role_policy.task,
    aws_iam_role_policy.execution,
  ]
}
