package com.mlsd.orderservice.event;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mlsd.orderservice.entity.Order;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class OrderEventPublisherTest {

    private StringRedisTemplate redisTemplate;
    private OrderEventPublisher publisher;

    @BeforeEach
    void setUp() {
        redisTemplate = mock(StringRedisTemplate.class);
        publisher = new OrderEventPublisher(redisTemplate, new ObjectMapper(), "orders");
    }

    @AfterEach
    void tearDown() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    private static Order order() {
        Order o = new Order();
        o.setId(12L);
        o.setCustomerEmail("a@b.fr");
        o.setTotalAmount(new BigDecimal("139.98"));
        o.setOrderDate(LocalDateTime.of(2026, 12, 20, 10, 0, 0, 123_000_000));
        return o;
    }

    @Test
    void publishOrderCreated_envoieLeJsonAttenduSurLeCanalOrders() {
        publisher.publishOrderCreated(order());

        verify(redisTemplate).convertAndSend("orders",
                "{\"type\":\"ORDER_CREATED\",\"orderId\":12,\"customerEmail\":\"a@b.fr\","
                        + "\"totalAmount\":\"139.98\",\"createdAt\":\"2026-12-20T10:00:00\"}");
    }

    @Test
    void publishOrderCreated_redisIndisponible_neLevePasDException() {
        when(redisTemplate.convertAndSend(anyString(), anyString()))
                .thenThrow(new RedisConnectionFailureException("Connection refused"));

        assertThatCode(() -> publisher.publishOrderCreated(order())).doesNotThrowAnyException();
    }

    @Test
    void publishOrderCreated_dansUneTransaction_attendLeCommit() {
        TransactionSynchronizationManager.initSynchronization();

        publisher.publishOrderCreated(order());
        verifyNoInteractions(redisTemplate);

        TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);
        verify(redisTemplate).convertAndSend(eq("orders"), anyString());
    }
}
