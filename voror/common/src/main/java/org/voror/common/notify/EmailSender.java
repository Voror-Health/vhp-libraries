package org.voror.common.notify;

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
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Properties;

public class EmailSender {
    private static final Logger LOG = LoggerFactory.getLogger(EmailSender.class);

    private final String fromAddress;
    private final String smtpHost;
    private final int smtpPort;
    private final String password;

    public EmailSender(String fromAddress, String smtpHost, int smtpPort, String password) {
        this.fromAddress = fromAddress;
        this.smtpHost = smtpHost;
        this.smtpPort = smtpPort;
        this.password = password;
    }

    public boolean sendEmail(String recipient, String subject, String bodyText) {
        return sendEmail(recipient, subject, bodyText, null);
    }

    public boolean sendEmail(String recipient, String subject, String bodyText, List<File> attachmentFiles) {
        List<String> recipients = new ArrayList<>();
        if (recipient != null && !recipient.isEmpty()) {
            recipients.add(recipient);
        }
        return sendEmail(recipients, subject, bodyText, attachmentFiles);
    }

    public boolean sendEmail(List<String> recipients, String subject, String bodyText) {
        return sendEmail(recipients, subject, bodyText, null);
    }

    public boolean sendEmail(List<String> recipients, String subject, String bodyText, List<File> attachmentFiles) {
        LOG.debug("Sending email");

        if (subject == null || subject.isEmpty()) {
            throw new RuntimeException("No subject found for email");
        }
        if (bodyText == null || bodyText.isEmpty()) {
            throw new RuntimeException("No body found for email");
        }
        if (recipients == null || recipients.isEmpty()) {
            throw new RuntimeException("No recipients found for email");
        }

        String recipientStr = String.join(",", recipients);

        Properties props = new Properties();
        props.put("mail.transport.protocol", "smtp");
        props.put("mail.host", smtpHost);
        props.put("mail.smtp.auth", "true");
        props.put("mail.smtp.port", String.valueOf(smtpPort));
        props.put("mail.smtp.socketFactory.port", String.valueOf(smtpPort));
        props.put("mail.smtp.socketFactory.class", "javax.net.ssl.SSLSocketFactory");
        props.put("mail.smtp.socketFactory.fallback", "false");

        Authenticator auth = new Authenticator() {
            @Override
            protected PasswordAuthentication getPasswordAuthentication() {
                return new PasswordAuthentication(fromAddress, password);
            }
        };
        Session session = Session.getInstance(props, auth);

        try {
            MimeMessage msg = new MimeMessage(session);
            msg.setSender(new InternetAddress(fromAddress));
            msg.setRecipients(Message.RecipientType.TO, InternetAddress.parse(recipientStr));
            msg.setSubject(subject);
            msg.setSentDate(new Date());

            Multipart multipart = new MimeMultipart();
            MimeBodyPart messagePart = new MimeBodyPart();
            messagePart.setText(bodyText);
            multipart.addBodyPart(messagePart);

            if (attachmentFiles != null) {
                for (File f : attachmentFiles) {
                    FileDataSource fileDataSource = new FileDataSource(f);
                    MimeBodyPart attachmentPart = new MimeBodyPart();
                    attachmentPart.setDataHandler(new DataHandler(fileDataSource));
                    attachmentPart.setFileName(fileDataSource.getName());
                    multipart.addBodyPart(attachmentPart);
                }
            }

            msg.setContent(multipart);
            Transport.send(msg, fromAddress, password);
            LOG.debug("Email sent");
            return true;

        } catch (Exception ex) {
            LOG.error("Failed to send email to " + recipients, ex);
            return false;
        }
    }
}
