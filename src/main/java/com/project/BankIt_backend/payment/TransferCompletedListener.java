package com.project.BankIt_backend.payment;

import com.project.BankIt_backend.kafka_.event.TransactionCompletedEvent;
import com.project.BankIt_backend.kafka_.producer.TransactionEventProducer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.CacheManager;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@RequiredArgsConstructor
@Slf4j
public class TransferCompletedListener {

    private final CacheManager cacheManager;
    private final TransactionEventProducer transactionEventProducer;

    //runs only after the transfer is saved, if the transfer fails this never runs
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onTransferCompleted(TransactionCompletedEvent event) {

        //the money has already moved, so an error here is only logged
        try {
            evictUserCaches(event.getSenderId());
            evictUserCaches(event.getReceiverId());
        } catch (Exception ex) {
            log.error("Could not clear cache for transaction {}", event.getTransactionId(), ex);
        }

        try {
            transactionEventProducer.publishTransaction(event);
        } catch (Exception ex) {
            log.error("Could not send transaction {} to Kafka", event.getTransactionId(), ex);
        }
    }

    private void evictUserCaches(Long userId) {
        cacheManager.getCache("data_analytics").evict(userId);
        cacheManager.getCache("balance").evict(userId);
    }
}