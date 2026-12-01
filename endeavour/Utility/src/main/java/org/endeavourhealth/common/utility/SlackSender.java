package org.endeavourhealth.common.utility;

import com.google.common.base.Strings;
import net.gpedro.integrations.slack.SlackApi;
import net.gpedro.integrations.slack.SlackAttachment;
import net.gpedro.integrations.slack.SlackException;
import net.gpedro.integrations.slack.SlackMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.Proxy;

public class SlackSender {
    private static final Logger LOG = LoggerFactory.getLogger(SlackSender.class);

    public static boolean sendSlackMessage(String slackUrl, String message) {
        return sendSlackMessage(slackUrl, message, null);
    }

    public static boolean sendSlackMessage(String slackUrl, String message, String attachment) {
        return sendSlackMessageImpl(slackUrl, message, attachment);
    }

    private static boolean sendSlackMessageImpl(String slackUrl, String message, String attachment) {

        SlackMessage slackMessage = new SlackMessage(message);

        if (!Strings.isNullOrEmpty(attachment)) {
            SlackAttachment slackAttachment = new SlackAttachment();
            slackAttachment.setFallback("Exception cannot be displayed");
            slackAttachment.setText("```" + attachment + "```");
            slackAttachment.addMarkdownAttribute("text"); //this tells Slack to apply the formatting to the text

            slackMessage.addAttachments(slackAttachment);
        }

        try {
            Proxy proxy = InternetProxyHelper.getProxy();
            SlackApi slackApi = new SlackApi(slackUrl, proxy);
            slackApi.call(slackMessage);
            return true;

        } catch (SlackException se) {
            LOG.error("Error sending Slack notification to " + slackUrl, se);
            return false;
        }
    }
}
