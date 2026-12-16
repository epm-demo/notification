package com.platform.notification.telegram;

record PollCollaborators(
        TelegramBotApi botApi,
        IncomingMessageHandler messageHandler,
        TelegramBot telegramBot) {}
