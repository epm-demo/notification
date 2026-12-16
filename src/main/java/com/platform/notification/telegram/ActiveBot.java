package com.platform.notification.telegram;

import java.net.URI;

public record ActiveBot(BotToken token, String username) {

    private static final String LINK_BASE = "https://t.me/";

    public URI link() {
        return URI.create(LINK_BASE + username);
    }

    public URI startLink(String startParameter) {
        return URI.create(LINK_BASE + username + "?start=" + startParameter);
    }
}
