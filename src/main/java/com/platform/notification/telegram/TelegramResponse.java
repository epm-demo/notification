package com.platform.notification.telegram;

import tools.jackson.databind.JsonNode;

record TelegramResponse(int statusCode, JsonNode body) {}
