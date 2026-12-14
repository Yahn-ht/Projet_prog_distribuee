package com.mlsd.orderservice.event;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mlsd.orderservice.entity.Order;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Publie les événements de commande sur Redis (pub/sub).
 * Une panne de Redis est seulement loggée : elle ne fait jamais échouer la commande.
 */
@Component
public class OrderEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(OrderEventPublisher.class);

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final String channel;

    public OrderEventPublisher(StringRedisTemplate redisTemplate, ObjectMapper objectMapper,
                               @Value("${orders.events.channel:orders}") String channel) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
        this.channel = channel;
    }

    /**
     * Publie ORDER_CREATED. Dans une transaction, l'envoi attend le commit :
     * on ne notifie pas une commande qui serait finalement annulée.
     */
    public void publishOrderCreated(Order order) {
        OrderCreatedEvent event = OrderCreatedEvent.from(order);
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    send(event);
                }
            });
        } else {
            send(event);
        }
    }

    void send(OrderCreatedEvent event) {
        try {
            String json = objectMapper.writeValueAsString(event);
            redisTemplate.convertAndSend(channel, json);
            log.info("Événement publié sur '{}' : {}", channel, json);
        } catch (Exception e) {
            log.error("Impossible de publier {} pour la commande {} : {}",
                    event.type(), event.orderId(), e.getMessage());
        }
    }
}
