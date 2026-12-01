package org.voror.common.notify;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

public class SlackSender {
    private static final Logger LOG = LoggerFactory.getLogger(SlackSender.class);

    private final String webhookUrl;
    private final String channel;
    private final HttpClient httpClient;

    public SlackSender(String webhookUrl, String channel) {
        this.webhookUrl = webhookUrl;
        this.channel = channel;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
    }

    public boolean sendSlackMessage(String message) {
        return sendSlackMessage(message, null);
    }

    public boolean sendSlackMessage(String message, String attachment) {
        StringBuilder json = new StringBuilder();
        json.append("{\"text\":\"").append(escapeJson(message)).append("\"");

        if (channel != null && !channel.isEmpty()) {
            json.append(",\"channel\":\"").append(escapeJson(channel)).append("\"");
        }

        if (attachment != null && !attachment.isEmpty()) {
            json.append(",\"attachments\":[{\"fallback\":\"Exception cannot be displayed\",");
            json.append("\"text\":\"```").append(escapeJson(attachment)).append("```\",");
            json.append("\"mrkdwn_in\":[\"text\"]}]");
        }

        json.append("}");

        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(webhookUrl))
                    .timeout(Duration.ofSeconds(30))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json.toString()))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            return response.statusCode() == 200;
        } catch (Exception e) {
            LOG.error("Error sending Slack notification to " + webhookUrl, e);
            return false;
        }
    }

    private String escapeJson(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");
    }
}
