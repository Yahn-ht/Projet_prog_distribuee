package com.mlsd.notificationservice.event;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mlsd.notificationservice.entity.Notification;
import com.mlsd.notificationservice.repository.NotificationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.redis.connection.DefaultMessage;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class OrderEventListenerTest {

    private NotificationRepository repository;
    private OrderEventListener listener;

    @BeforeEach
    void setUp() {
        repository = mock(NotificationRepository.class);
        listener = new OrderEventListener(repository, new ObjectMapper());
    }

    private void receive(String json) {
        listener.onMessage(new DefaultMessage("orders".getBytes(StandardCharsets.UTF_8),
                json.getBytes(StandardCharsets.UTF_8)), null);
    }

    @Test
    void orderCreated_enregistreUneNotification() {
        receive("{\"type\":\"ORDER_CREATED\",\"orderId\":12,\"customerEmail\":\"a@b.fr\","
                + "\"totalAmount\":\"139.98\",\"createdAt\":\"2026-12-20T10:00:00\"}");

        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(repository).save(captor.capture());
        Notification n = captor.getValue();
        assertThat(n.getOrderId()).isEqualTo(12L);
        assertThat(n.getEmail()).isEqualTo("a@b.fr");
        assertThat(n.getMessage()).isEqualTo("Commande #12 confirmée (139.98 €)");
        assertThat(n.getReceivedAt()).isNotNull();
    }

    @Test
    void jsonInvalide_estIgnoreSansPlanter() {
        assertThatCode(() -> receive("test")).doesNotThrowAnyException();
        assertThatCode(() -> receive("{\"type\":")).doesNotThrowAnyException();
        verify(repository, never()).save(any());
    }

    @Test
    void autreTypeOuEvenementIncomplet_estIgnore() {
        receive("{\"type\":\"ORDER_CANCELLED\",\"orderId\":12,\"customerEmail\":\"a@b.fr\",\"totalAmount\":\"1.00\"}");
        receive("{\"type\":\"ORDER_CREATED\",\"orderId\":12}");
        verify(repository, never()).save(any());
    }
}
