package com.mlsd.orderservice.service;

import com.mlsd.orderservice.dto.OrderItemRequest;
import com.mlsd.orderservice.dto.OrderRequest;
import com.mlsd.orderservice.entity.Order;
import com.mlsd.orderservice.entity.OrderStatus;
import com.mlsd.orderservice.exception.OrderNotFoundException;
import com.mlsd.orderservice.repository.OrderRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class OrderServiceTest {

    private OrderRepository orderRepository;
    private OrderService orderService;

    @BeforeEach
    void setUp() {
        orderRepository = mock(OrderRepository.class);
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));
        orderService = new OrderService(orderRepository);
    }

    @Test
    void placeOrder_creeLesLignesEtLeStatutPending() {
        OrderRequest request = new OrderRequest("client@test.fr",
                List.of(new OrderItemRequest(1L, 2), new OrderItemRequest(3L, 1)));

        Order order = orderService.placeOrder(request);

        assertThat(order.getCustomerEmail()).isEqualTo("client@test.fr");
        assertThat(order.getStatus()).isEqualTo(OrderStatus.PENDING);
        assertThat(order.getOrderDate()).isNotNull();
        assertThat(order.getItems()).hasSize(2);
        assertThat(order.getItems().get(0).getProductId()).isEqualTo(1L);
        assertThat(order.getItems().get(0).getQuantity()).isEqualTo(2);
        assertThat(order.getItems().get(0).getOrder()).isSameAs(order);
        // Pas encore de prix tant que product-service n'est pas appelé (T2.4)
        assertThat(order.getTotalAmount()).isEqualByComparingTo(BigDecimal.ZERO);
        verify(orderRepository).save(order);
    }

    @Test
    void getOrder_inexistant_leveOrderNotFound() {
        when(orderRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> orderService.getOrder(99L))
                .isInstanceOf(OrderNotFoundException.class)
                .hasMessage("Commande non trouvée : 99");
    }

    @Test
    void getOrders_sansEmail_renvoieTout_avecEmail_filtre() {
        orderService.getOrders(null);
        verify(orderRepository).findAll();

        orderService.getOrders("client@test.fr");
        verify(orderRepository).findByCustomerEmail("client@test.fr");
    }
}
