package com.platform.notification.telegram;

import java.util.List;

public record UpdateBatch(long nextOffset, List<IncomingMessage> messages) {}
