data "aws_caller_identity" "current" {}

data "aws_partition" "current" {}

data "aws_region" "current" {}

locals {
  foundation_path = "/epm-demo/foundation"
  required_foundation_parameters = formatlist("${local.foundation_path}/%s", [
    "subnets/public",
    "sg/notification-task",
    "ecs/cluster-name",
    "ecs/cluster-arn",
    "sns/events-topic-arn",
    "sns/alarms-topic-arn",
  ])

  foundation = zipmap(
    [for name in data.aws_ssm_parameters_by_path.foundation.names : trimprefix(name, "${local.foundation_path}/")],
    nonsensitive(data.aws_ssm_parameters_by_path.foundation.values),
  )
}

data "aws_ssm_parameters_by_path" "foundation" {
  path      = local.foundation_path
  recursive = true

  lifecycle {
    postcondition {
      condition     = length(setsubtract(local.required_foundation_parameters, self.names)) == 0
      error_message = "Missing foundation SSM parameters: ${join(", ", sort(setsubtract(local.required_foundation_parameters, self.names)))}. Apply epm-demo/infra foundation first."
    }
  }
}

data "aws_ecr_repository" "service" {
  name = "epm-demo/notification"
}

data "aws_sesv2_email_identity" "sender" {
  email_identity = "aws.epm.demo@gmail.com"

  lifecycle {
    postcondition {
      condition     = self.verified_for_sending_status
      error_message = "SES identity ${self.email_identity} is not verified for sending, so notification cannot send email from it."
    }
  }
}
