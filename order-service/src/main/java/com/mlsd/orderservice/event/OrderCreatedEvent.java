package com.mlsd.orderservice.event;

import com.mlsd.orderservice.entity.Order;

import java.math.RoundingMode;
import java.time.format.DateTimeFormatter;

/**
 * Message publié sur le canal Redis "orders" (format défini dans T2.8), par exemple :
 * {"type":"ORDER_CREATED","orderId":12,"customerEmail":"a@b.fr","totalAmount":"139.98","createdAt":"2026-12-20T10:00:00"}
 * Le montant est une chaîne pour garder la précision de BigDecimal.
 */
public record OrderCreatedEvent(String type, Long orderId, String customerEmail,
                                String totalAmount, String createdAt) {

    public static final String TYPE = "ORDER_CREATED";
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    public static OrderCreatedEvent from(Order order) {
        return new OrderCreatedEvent(
                TYPE,
                order.getId(),
                order.getCustomerEmail(),
                order.getTotalAmount().setScale(2, RoundingMode.HALF_UP).toPlainString(),
                order.getOrderDate().format(DATE_FORMAT));
    }
}
