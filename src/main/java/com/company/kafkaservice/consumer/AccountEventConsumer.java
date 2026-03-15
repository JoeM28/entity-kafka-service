package com.company.kafkaservice.consumer;

import com.company.kafkaservice.service.EmailNotificationService;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

/**
 * Kafka consumer that listens to the entity.accounts topic.
 *
 * The Couchbase source connector publishes every document mutation as a
 * raw JSON byte[] value (via ByteArrayConverter + RawJsonSourceHandler).
 *
 * On each message this consumer forwards the JSON payload to the email
 * notification service, which sends it to the configured recipient.
 */
@Component
public class AccountEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(AccountEventConsumer.class);

    private final EmailNotificationService emailService;

    public AccountEventConsumer(EmailNotificationService emailService) {
        this.emailService = emailService;
    }

    @KafkaListener(topics = "${kafka.topic.account}", groupId = "entity-kafka-email-group")
    public void consume(ConsumerRecord<String, byte[]> record) {
        String documentId = record.key();
        String json = new String(record.value(), StandardCharsets.UTF_8);

        log.debug("Received Couchbase event — key: {}, payload length: {} bytes", documentId, record.value().length);

        emailService.sendAccountEvent(documentId, json);
    }
}
