resource "aws_dynamodb_table" "notification" {
  name         = "notification"
  billing_mode = "PAY_PER_REQUEST"
  hash_key     = "clientId"
  range_key    = "channel"

  attribute {
    name = "clientId"
    type = "S"
  }

  attribute {
    name = "channel"
    type = "S"
  }

  ttl {
    attribute_name = "expiresAt"
    enabled        = true
  }
}
