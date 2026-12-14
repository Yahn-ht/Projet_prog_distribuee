package com.mlsd.orderservice.service;

import com.mlsd.orderservice.client.ProductClient;
import com.mlsd.orderservice.client.ProductInfo;
import com.mlsd.orderservice.client.StockResult;
import com.mlsd.orderservice.dto.OrderItemRequest;
import com.mlsd.orderservice.dto.OrderRequest;
import com.mlsd.orderservice.entity.Order;
import com.mlsd.orderservice.entity.OrderStatus;
import com.mlsd.orderservice.event.OrderEventPublisher;
import com.mlsd.orderservice.exception.InsufficientStockException;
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
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

class OrderServiceTest {

    private OrderRepository orderRepository;
    private ProductClient productClient;
    private OrderEventPublisher eventPublisher;
    private OrderService orderService;

    @BeforeEach
    void setUp() {
        orderRepository = mock(OrderRepository.class);
        productClient = mock(ProductClient.class);
        eventPublisher = mock(OrderEventPublisher.class);
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));
        when(productClient.decreaseStock(anyLong(), anyInt())).thenReturn(new StockResult(true, "ok", 0));
        when(productClient.getProduct(1L)).thenReturn(new ProductInfo(1L, "Clavier", new BigDecimal("89.99"), 15));
        when(productClient.getProduct(3L)).thenReturn(new ProductInfo(3L, "Écran", new BigDecimal("249.99"), 5));
        orderService = new OrderService(orderRepository, productClient, eventPublisher);
    }

    @Test
    void placeOrder_confirmeLaCommandeAvecNomsPrixEtTotal() {
        OrderRequest request = new OrderRequest("client@test.fr",
                List.of(new OrderItemRequest(1L, 2), new OrderItemRequest(3L, 1)));

        Order order = orderService.placeOrder(request);

        assertThat(order.getCustomerEmail()).isEqualTo("client@test.fr");
        assertThat(order.getStatus()).isEqualTo(OrderStatus.CONFIRMED);
        assertThat(order.getOrderDate()).isNotNull();
        assertThat(order.getItems()).hasSize(2);
        assertThat(order.getItems().get(0).getProductName()).isEqualTo("Clavier");
        assertThat(order.getItems().get(0).getUnitPrice()).isEqualByComparingTo("89.99");
        assertThat(order.getItems().get(0).getOrder()).isSameAs(order);
        // 2 x 89.99 + 1 x 249.99
        assertThat(order.getTotalAmount()).isEqualByComparingTo("429.97");
        verify(productClient).decreaseStock(1L, 2);
        verify(productClient).decreaseStock(3L, 1);
        verify(orderRepository).save(order);
        verify(eventPublisher).publishOrderCreated(order);
    }

    @Test
    void placeOrder_stockInsuffisant_rejetteSansToucherAuStock() {
        // Le 1er produit est disponible, mais pas le 2e : aucun stock ne doit bouger
        OrderRequest request = new OrderRequest("client@test.fr",
                List.of(new OrderItemRequest(1L, 2), new OrderItemRequest(3L, 6)));

        assertThatThrownBy(() -> orderService.placeOrder(request))
                .isInstanceOf(InsufficientStockException.class)
                .hasMessage("Stock insuffisant pour le produit 3 : 5 disponible(s), 6 demandé(s)");
        verify(productClient, never()).decreaseStock(anyLong(), anyInt());
        verify(orderRepository, never()).save(any());
        verify(eventPublisher, never()).publishOrderCreated(any());
    }

    @Test
    void placeOrder_memeProduitSurDeuxLignes_verifieLaQuantiteTotale() {
        OrderRequest request = new OrderRequest("client@test.fr",
                List.of(new OrderItemRequest(3L, 3), new OrderItemRequest(3L, 3)));

        assertThatThrownBy(() -> orderService.placeOrder(request))
                .isInstanceOf(InsufficientStockException.class);
        verify(productClient, never()).decreaseStock(anyLong(), anyInt());
    }

    @Test
    void placeOrder_decreaseStockRefuse_leveInsufficientStock() {
        // Cas d'une commande concurrente qui a pris le stock entre GetProduct et DecreaseStock
        when(productClient.decreaseStock(1L, 2)).thenReturn(new StockResult(false, "Stock insuffisant", 1));

        assertThatThrownBy(() -> orderService.placeOrder(
                new OrderRequest("client@test.fr", List.of(new OrderItemRequest(1L, 2)))))
                .isInstanceOf(InsufficientStockException.class);
        verify(orderRepository, never()).save(any());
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
