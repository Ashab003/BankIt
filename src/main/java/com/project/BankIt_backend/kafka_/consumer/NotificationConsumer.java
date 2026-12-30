package com.project.BankIt_backend.kafka_.consumer;

import com.project.BankIt_backend.kafka_.event.TransactionCompletedEvent;
import com.project.BankIt_backend.notification.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import static com.project.BankIt_backend.kafka_.config.KafkaTopicConfig.TRANSACTION_TOPIC;

@Component
@RequiredArgsConstructor
@Slf4j
public class NotificationConsumer {

    private final NotificationService notificationService;

    @KafkaListener(
            topics = TRANSACTION_TOPIC,
            groupId = "notification-group"
    )
    public void consume(TransactionCompletedEvent transactionCompletedEvent){

        log.info("Notification Sent for {}", transactionCompletedEvent.getTransactionId());

        notificationService.createNotification(
                transactionCompletedEvent.getSenderId(),
                transactionCompletedEvent.getReceiverId(),
                transactionCompletedEvent.getTitle(),
                transactionCompletedEvent.getNotificationMessage(),
                transactionCompletedEvent.getNotificationType()
        );
    }
}
