package org.voror.common.notify;

public class SlackHelper {
    private String webhookUrl;
    private String channel;
    private int timeout;

    public SlackHelper() {}

    public SlackHelper(String webhookUrl, String channel, int timeout) {
        this.webhookUrl = webhookUrl;
        this.channel = channel;
        this.timeout = timeout;
    }

    public SlackHelper(String webhookUrl, Channel channel, int timeout) {
        this.webhookUrl = webhookUrl;
        this.channel = channel != null ? channel.name() : null;
        this.timeout = timeout;
    }

    public static void sendSlackMessage(String message) {
        // Stub - actual implementation sends to Slack webhook
    }

    public enum Channel {
        ALERTS;
        public String getChannelDisplayName() { return name().toLowerCase(); }
    }
}
