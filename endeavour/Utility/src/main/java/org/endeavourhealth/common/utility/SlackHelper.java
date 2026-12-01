package org.endeavourhealth.common.utility;


import com.fasterxml.jackson.databind.JsonNode;
import com.google.common.base.Strings;
import org.apache.commons.io.FileUtils;
import org.endeavourhealth.common.config.ConfigManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.*;

public class SlackHelper {
    private static final Logger LOG = LoggerFactory.getLogger(SlackHelper.class);

    private static Map<String, Set<String>> cachedTargets = null;

    //enum to define the channels we can send to
    public enum Channel {
        ReportSchedulerAlerts("ReportScheduler", "Report Scheduler"),
        QueueReaderAlerts("QueueReader", "Queue Reader"),
        SftpReaderAlerts("SftpReader", "SFTP Reader"),
        SftpReaderReceipts("SftpReaderReceipts", "SFTP Reader Receipts"),
        EnterprisePersonUpdaterAlerts("EnterprisePersonUpdater", "Enterprise Person Updater"),
        EnterpriseAgeUpdaterAlerts("EnterpriseAgeUpdater", "Enterprise Age Updater"),
        Hl7ReceiverAlertsBarts("Hl7ReceiverBarts", "HL7 Receiver (Barts)"),
        Hl7ReceiverAlertsHomerton("Hl7ReceiverHomerton", "HL7 Receiver (Homerton)"),
        JDBCReaderAlertsHomerton("JDBCReaderAlertsHomerton", "Homerton JDBC Reader"),
        Hl7Receiver("Hl7Receiver", "HL7 Receiver"),
        RemoteFilerAlerts("RemoteFiler", "Remote Filer"),
        MessagingApi("MessagingApi", "Messaging API"),
        QueryTool("QueryTool", "Query Tool"),
        FhirMappingArchiver("FhirMappingArchiver", "FHIR Mapping Archiver"),
        SubscriberCohortRecalculator("SubscriberCohortRecalculator", "Subscriber Cohort Recalculator"),
        Hl7MappingAlerts("Hl7MappingAlerts", "HL7 Mapping Alerts"),
        HL7v2MessageSender("HL7v2MessageSender", "HL7v2 Message Sender"),
        HL7v2Api("HL7v2Api", "HL7v2 API"),
        Hl7v2Receiver("Hl7v2Receiver", "HL7v2 Receiver"),
        CIEFhirExtractor("CIEFhirExtractor", "CIE(PKB) FHIR Extractor");

        private String channelName;
        private String displayName;

        Channel(String channelName, String displayName) {
            this.channelName = channelName;
            this.displayName = displayName;
        }

        public String getChannelName() {
            return channelName;
        }

        public String getChannelDisplayName() {
            return displayName;
        }
    };


    public static void sendSlackMessage(Channel channel, String message) {
        sendSlackMessage(channel, message, (String)null);
    }

    public static void sendSlackMessage(Channel channel, String message, Throwable ex) {

        String attachmentStr = null;
        if (ex != null) {

            StringWriter sw = new StringWriter();
            PrintWriter pw = new PrintWriter(sw);
            ex.printStackTrace(pw);
            attachmentStr = sw.toString();
        }

        sendSlackMessage(channel, message, attachmentStr);
    }

    public static void sendSlackMessage(Channel channel, String message, String attachment) {

        Set<String> targets = findTargets(channel);
        if (targets == null || targets.isEmpty()) {
            LOG.info("No Slack URL set for alerting to channel " + channel);
            return;
        }

        for (String target: targets) {
            boolean sentOk;

            if (isEmail(target)) {
                sentOk = sendEmail(target, channel, message, attachment);

            } else {
                sentOk = SlackSender.sendSlackMessage(target, message, attachment);
            }

            if (!sentOk) {
                LOG.error("Failed to send message to " + target);
                LOG.error("Message: " + message);
                if (!Strings.isNullOrEmpty(attachment)) {
                    LOG.error("Attachment: " + attachment);
                }
            }
        }
    }

    private static boolean sendEmail(String target, Channel channel, String message, String attachment) {

        //we need to write the attachment to file so the email functionality can pick it up
        List<File> attachments = new ArrayList<>();

        File tempDir = null;
        if (!Strings.isNullOrEmpty(attachment)) {
            try {
                tempDir = FileHelper.getTempDirRandomSubdirectory();
                File f = new File(tempDir, "Attachment.txt");
                FileUtils.writeStringToFile(f, attachment);
                attachments.add(f);
            } catch (Exception ex) {
                LOG.error("Failed to write attachment text to file", ex);
                return false;
            }
        }

        String subject = "DDS Alert: " + channel.getChannelDisplayName();

        boolean sentOk = EmailSender.sendEmail(target, subject, message, attachments);

        if (tempDir != null) {
            try {
                FileHelper.deleteRecursiveIfExists(tempDir);
            } catch (Exception ex) {
                LOG.error("Failed to delete attachment temporary directory " + tempDir, ex);
            }
        }

        return sentOk;
    }

    /**
     * simple check to see if it looks like an email
     */
    private static boolean isEmail(String target) {
        return target.contains("@");
    }


    private static Set<String> findTargets(Channel channel) {
        if (cachedTargets == null) {
            cachedTargets = readConfig();
        }

        return cachedTargets.get(channel.getChannelName());
    }

    private static synchronized Map<String, Set<String>> readConfig() {

        Map<String, Set<String>> ret = new HashMap<>();

        try {
            JsonNode node = ConfigManager.getConfigurationAsJson("slack");
            if (node == null) {
                LOG.error("No config record found for slack");
                return ret;
            }

            Iterator<String> it = node.fieldNames();
            while (it.hasNext()) {
                String field = it.next();
                JsonNode child = node.get(field);

                Set<String> targets = new HashSet<>();

                //if the child is an array, then get each element out and add to the targets set
                if (child.isArray()) {
                    for (int i=0; i<child.size(); i++) {
                        JsonNode arrNode = child.get(i);
                        String url = arrNode.asText();
                        if (!Strings.isNullOrEmpty(url)) {
                            targets.add(url);
                        }
                    }

                } else {
                    //if the child is just a node then it is the target
                    String url = child.asText();
                    if (!Strings.isNullOrEmpty(url)) {
                        targets.add(url);
                    }
                }

                if (targets.isEmpty()) {
                    LOG.error("No target URL/email for channel " + field);
                }

                ret.put(field, targets);
            }

        } catch (Exception ex) {
            LOG.error("Error reading in slack config", ex);
        }

        return ret;
    }


}

