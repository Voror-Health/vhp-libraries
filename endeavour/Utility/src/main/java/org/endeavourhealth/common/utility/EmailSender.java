package org.endeavourhealth.common.utility;

import com.fasterxml.jackson.databind.JsonNode;
import com.google.common.base.Strings;
import org.endeavourhealth.common.config.ConfigManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.activation.DataHandler;
import javax.activation.FileDataSource;
import javax.mail.*;
import javax.mail.internet.InternetAddress;
import javax.mail.internet.MimeBodyPart;
import javax.mail.internet.MimeMessage;
import javax.mail.internet.MimeMultipart;
import java.io.File;
import java.net.Proxy;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Properties;

/**
 * sends an email from the DDS "noreply" address
 */
public class EmailSender {
    private static final Logger LOG = LoggerFactory.getLogger(EmailSender.class);

    public static boolean sendEmail(String recipient, String subject, String bodyText) {
        return sendEmail(recipient, subject, bodyText, null);
    }

    public static boolean sendEmail(String recipient, String subject, String bodyText, List<File> attachmentFiles) {
        List<String> recipients = new ArrayList<>();
        if (!Strings.isNullOrEmpty(recipient)) {
            recipients.add(recipient);
        }

        return sendEmail(recipients, subject, bodyText, attachmentFiles);
    }

    public static boolean sendEmail(List<String> recipients, String subject, String bodyText) {
        return sendEmail(recipients, subject, bodyText, null);
    }

    public static boolean sendEmail(List<String> recipients, String subject, String bodyText, List<File> attachmentFiles) {
        return sendEmailImpl(recipients, subject, bodyText, attachmentFiles);
    }

    private static boolean sendEmailImpl(List<String> recipients, String subject, String bodyText, List<File> attachmentFiles) {
        LOG.debug("Sending email");

        if (Strings.isNullOrEmpty(subject)) {
            throw new RuntimeException("No subject found for email");
        }

        if (Strings.isNullOrEmpty(bodyText)) {
            throw new RuntimeException("No body found for email");
        }

        if (recipients == null || recipients.isEmpty()) {
            throw new RuntimeException("No recipients found for email");
        }

        //Java Mail parsing expects commas
        //String recipientStr = String.join("; ", recipients);
        String recipientStr = String.join(",", recipients);

        JsonNode json = null;
        try {
            json = ConfigManager.getConfigurationAsJson("email");

        } catch (Exception ex) {
            LOG.error("Error reading email config record", ex);
            return false;
            //throw new RuntimeException("Failed to read email config JSON", ex);
        }

        if (json == null) {
            LOG.error("No config record found for email - cannot send email to " + recipients);
            return false;
        }

        String fromAddress = json.get("sendFromAddress").asText();
        String smtpHost = json.get("smtpHost").asText();
        int smtpPort = json.get("smtpPort").asInt();
        String password = json.get("password").asText();
        boolean debug = json.has("debug") && json.get("debug").asBoolean();

        // Creates a Session with the following properties.
        Properties props = new Properties();
        props.put("mail.transport.protocol", "smtp");
        props.put("mail.host", smtpHost);
        props.put("mail.smtp.auth", "true");
        props.put("mail.smtp.port", "" + smtpPort);
        props.put("mail.debug", "" + debug);
        props.put("mail.smtp.socketFactory.port", "" + smtpPort);
        props.put("mail.smtp.socketFactory.class","javax.net.ssl.SSLSocketFactory");
        props.put("mail.smtp.socketFactory.fallback", "false");

        String proxyUrl = InternetProxyHelper.getProxyUrl();
        if (!Strings.isNullOrEmpty(proxyUrl)) {
            props.put("mail.protocol.proxy.host", proxyUrl);
        }
        Integer proxyPort = InternetProxyHelper.getProxyPort();
        if (proxyPort != null) {
            props.put("mail.protocol.proxy.port", "" + proxyPort);
        }

        Authenticator auth = new Authenticator() {
            protected PasswordAuthentication getPasswordAuthentication() {
                return new PasswordAuthentication(fromAddress, password);
            }
        };
        Session session = Session.getInstance(props, auth);
        //Session session = Session.getDefaultInstance(props);

        // Create an Internet mail msg.
        try {
            MimeMessage msg = new MimeMessage(session);
            msg.setSender(new InternetAddress(fromAddress));
            msg.setRecipients(Message.RecipientType.TO, InternetAddress.parse(recipientStr));
            msg.setSubject(subject);
            msg.setContent(msg, "text/plain");
            msg.setSentDate(new Date());

            // Create Multipart E-Mail.
            Multipart multipart = new MimeMultipart();

            // Set the email msg text.
            MimeBodyPart messagePart = new MimeBodyPart();
            if (!Strings.isNullOrEmpty(bodyText)) {
                messagePart.setText(bodyText);
            }
            multipart.addBodyPart(messagePart);

            // Set the email attachment file
            for (File f : attachmentFiles) {
                FileDataSource fileDataSource = new FileDataSource(f);

                MimeBodyPart attachmentPart = new MimeBodyPart();
                attachmentPart.setDataHandler(new DataHandler(fileDataSource));
                attachmentPart.setFileName(fileDataSource.getName());

                multipart.addBodyPart(attachmentPart);
            }

            msg.setContent(multipart);

            // to authenticate to the mail server.
            Transport.send(msg, fromAddress, password);
            LOG.debug("Email sent");
            return true;

        } catch (Exception ex) {
            LOG.error("Failed to send email to " + recipients, ex);
            return false;
        }
    }
}
