package com.mlsd.notificationservice.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Message reçu sur le canal Redis "orders", publié par order-service (format défini dans T2.8) :
 * {"type":"ORDER_CREATED","orderId":12,"customerEmail":"a@b.fr","totalAmount":"139.98","createdAt":"2026-12-20T10:00:00"}
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record OrderCreatedEvent(String type, Long orderId, String customerEmail,
                                String totalAmount, String createdAt) {

    public static final String TYPE = "ORDER_CREATED";
}
