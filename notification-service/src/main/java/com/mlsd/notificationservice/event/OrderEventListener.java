package com.mlsd.notificationservice.event;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mlsd.notificationservice.entity.Notification;
import com.mlsd.notificationservice.repository.NotificationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.connection.Message;
import org.springframework.data.redis.connection.MessageListener;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;

/**
 * Écoute le canal Redis "orders" (abonnement dans RedisConfig) et enregistre une notification
 * pour chaque ORDER_CREATED. Un message illisible est loggé et ignoré : le service ne plante pas.
 */
@Component
public class OrderEventListener implements MessageListener {

    private static final Logger log = LoggerFactory.getLogger(OrderEventListener.class);

    private final NotificationRepository repository;
    private final ObjectMapper objectMapper;

    public OrderEventListener(NotificationRepository repository, ObjectMapper objectMapper) {
        this.repository = repository;
        this.objectMapper = objectMapper;
    }

    @Override
    public void onMessage(Message message, byte[] pattern) {
        handle(new String(message.getBody(), StandardCharsets.UTF_8));
    }

    void handle(String json) {
        OrderCreatedEvent event;
        try {
            event = objectMapper.readValue(json, OrderCreatedEvent.class);
        } catch (JsonProcessingException e) {
            log.warn("Message illisible ignoré : {}", json);
            return;
        }

        if (!OrderCreatedEvent.TYPE.equals(event.type())) {
            log.info("Événement de type '{}' ignoré", event.type());
            return;
        }
        if (event.orderId() == null || event.customerEmail() == null || event.totalAmount() == null) {
            log.warn("Événement ORDER_CREATED incomplet ignoré : {}", json);
            return;
        }

        String text = "Commande #%d confirmée (%s €)".formatted(event.orderId(), event.totalAmount());
        repository.save(new Notification(event.orderId(), event.customerEmail(), text, LocalDateTime.now()));
        log.info("Notification enregistrée pour {} : {}", event.customerEmail(), text);
    }
}
