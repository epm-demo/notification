locals {
  account_id               = data.aws_caller_identity.current.account_id
  permissions_boundary_arn = "arn:${data.aws_partition.current.partition}:iam::${local.account_id}:policy/epm-demo-ci-boundary-notification"
  telegram_secret_name     = "epm-demo/telegram-bot-token"
  telegram_secret_arn      = "arn:${data.aws_partition.current.partition}:secretsmanager:${data.aws_region.current.region}:${local.account_id}:secret:${local.telegram_secret_name}-??????"
}

data "aws_iam_policy_document" "task_assume" {
  statement {
    actions = ["sts:AssumeRole"]

    principals {
      type        = "Service"
      identifiers = ["ecs-tasks.amazonaws.com"]
    }

    condition {
      test     = "StringEquals"
      variable = "aws:SourceAccount"
      values   = [local.account_id]
    }

    condition {
      test     = "ArnLike"
      variable = "aws:SourceArn"
      values   = ["arn:${data.aws_partition.current.partition}:ecs:${data.aws_region.current.region}:${local.account_id}:*"]
    }
  }
}

data "aws_iam_policy_document" "execution_assume" {
  statement {
    actions = ["sts:AssumeRole"]

    principals {
      type        = "Service"
      identifiers = ["ecs-tasks.amazonaws.com"]
    }
  }
}

resource "aws_iam_role" "task" {
  name                 = "epm-demo-notification-task"
  assume_role_policy   = data.aws_iam_policy_document.task_assume.json
  permissions_boundary = local.permissions_boundary_arn
}

data "aws_iam_policy_document" "task" {
  statement {
    sid = "ConsumeEvents"
    actions = [
      "sqs:GetQueueUrl",
      "sqs:ReceiveMessage",
      "sqs:DeleteMessage",
      "sqs:ChangeMessageVisibility",
      "sqs:GetQueueAttributes",
    ]
    resources = [aws_sqs_queue.events.arn]
  }

  statement {
    sid       = "UseRecipients"
    actions   = ["dynamodb:GetItem", "dynamodb:UpdateItem"]
    resources = [aws_dynamodb_table.recipients.arn]
  }

  statement {
    sid       = "FindRecipientsBySubject"
    actions   = ["dynamodb:Query"]
    resources = ["${aws_dynamodb_table.recipients.arn}/index/*"]
  }

  statement {
    sid       = "UseTelegramCodes"
    actions   = ["dynamodb:PutItem", "dynamodb:DeleteItem"]
    resources = [aws_dynamodb_table.telegram_codes.arn]
  }

  statement {
    sid       = "UseInbox"
    actions   = ["dynamodb:PutItem", "dynamodb:DeleteItem"]
    resources = [aws_dynamodb_table.inbox.arn]
  }

  statement {
    sid       = "ReadTelegramBotToken"
    actions   = ["secretsmanager:GetSecretValue"]
    resources = [local.telegram_secret_arn]
  }

  statement {
    sid       = "SendEmail"
    actions   = ["ses:SendEmail"]
    resources = [data.aws_sesv2_email_identity.sender.arn]
  }

  statement {
    sid       = "WriteTraces"
    actions   = ["xray:PutTraceSegments"]
    resources = ["*"]
  }
}

resource "aws_iam_role_policy" "task" {
  name   = "runtime"
  role   = aws_iam_role.task.id
  policy = data.aws_iam_policy_document.task.json
}

resource "aws_iam_role" "execution" {
  name                 = "epm-demo-notification-exec"
  assume_role_policy   = data.aws_iam_policy_document.execution_assume.json
  permissions_boundary = local.permissions_boundary_arn
}

data "aws_iam_policy_document" "execution" {
  statement {
    sid       = "AuthenticateToEcr"
    actions   = ["ecr:GetAuthorizationToken"]
    resources = ["*"]
  }

  statement {
    sid = "PullImage"
    actions = [
      "ecr:BatchGetImage",
      "ecr:GetDownloadUrlForLayer",
      "ecr:BatchCheckLayerAvailability",
    ]
    resources = [data.aws_ecr_repository.service.arn]
  }

  statement {
    sid       = "WriteLogs"
    actions   = ["logs:CreateLogStream", "logs:PutLogEvents"]
    resources = ["${aws_cloudwatch_log_group.service.arn}:*"]
  }
}

resource "aws_iam_role_policy" "execution" {
  name   = "task-start"
  role   = aws_iam_role.execution.id
  policy = data.aws_iam_policy_document.execution.json
}
