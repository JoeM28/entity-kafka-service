package com.company.kafkaservice.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

/**
 * Sends an email for every account event received from Kafka.
 *
 * The JSON payload from the Couchbase source connector is pretty-printed
 * before being placed in the email body so it's readable in a mail client.
 *
 * Gmail setup:
 *   1. Enable 2-Step Verification on your Google account.
 *   2. Create an App Password at: Google Account → Security → App passwords.
 *   3. Pass it as MAIL_PASSWORD env var — never use your regular Google password.
 */
@Service
public class EmailNotificationService {

    private static final Logger log = LoggerFactory.getLogger(EmailNotificationService.class);

    private final JavaMailSender mailSender;
    private final ObjectMapper objectMapper;

    @Value("${email.to}")
    private String emailTo;

    @Value("${email.from}")
    private String emailFrom;

    public EmailNotificationService(JavaMailSender mailSender) {
        this.mailSender = mailSender;
        this.objectMapper = new ObjectMapper();
    }

    public void sendAccountEvent(String documentId, String json) {
        try {
            String prettyJson = prettyPrint(json);
            String subject = "Entity Account Event — Document ID: " + documentId;
            String body = buildEmailBody(documentId, prettyJson);

            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, false, "UTF-8");
            helper.setFrom(emailFrom);
            helper.setTo(emailTo);
            helper.setSubject(subject);
            helper.setText(body, false);   // plain text — set to true for HTML

            mailSender.send(message);
            log.info("Email sent for document ID: {}", documentId);

        } catch (Exception e) {
            // Log but don't rethrow — a failed email should not cause Kafka offset rollback
            log.error("Failed to send email for document ID: {} — {}", documentId, e.getMessage(), e);
        }
    }

    private String buildEmailBody(String documentId, String prettyJson) {
        return "A Couchbase account document was created or updated.\n\n"
                + "Document ID : " + documentId + "\n"
                + "─────────────────────────────────────────────\n\n"
                + prettyJson
                + "\n\n─────────────────────────────────────────────\n"
                + "Source      : entity.accounts (Kafka topic)\n"
                + "Connector   : couchbase-source (Kafka Connect)\n";
    }

    private String prettyPrint(String json) {
        try {
            Object parsed = objectMapper.readValue(json, Object.class);
            return objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(parsed);
        } catch (Exception e) {
            // Return raw if not valid JSON (e.g. deletion tombstone)
            return json;
        }
    }
}
