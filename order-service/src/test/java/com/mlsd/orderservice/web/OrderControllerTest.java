package com.mlsd.orderservice.web;

import com.mlsd.orderservice.dto.OrderRequest;
import com.mlsd.orderservice.entity.Order;
import com.mlsd.orderservice.entity.OrderStatus;
import com.mlsd.orderservice.exception.ApiExceptionHandler;
import com.mlsd.orderservice.exception.OrderNotFoundException;
import com.mlsd.orderservice.service.OrderService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Tests du controller en MockMvc "standalone" (indépendant des annotations de test Spring Boot).
 */
class OrderControllerTest {

    private OrderService orderService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        orderService = mock(OrderService.class);
        mockMvc = MockMvcBuilders.standaloneSetup(new OrderController(orderService))
                .setControllerAdvice(new ApiExceptionHandler())
                .build();
    }

    private static Order order(Long id, String email) {
        Order o = new Order();
        o.setId(id);
        o.setCustomerEmail(email);
        o.setStatus(OrderStatus.CONFIRMED);
        o.setTotalAmount(BigDecimal.ZERO);
        return o;
    }

    @Test
    void placeOrder_renvoie201AvecLocation() throws Exception {
        when(orderService.placeOrder(any(OrderRequest.class))).thenReturn(order(7L, "a@b.fr"));

        mockMvc.perform(post("/api/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"customerEmail\":\"a@b.fr\",\"items\":[{\"productId\":1,\"quantity\":2}]}"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/orders/7"))
                .andExpect(jsonPath("$.id").value(7))
                .andExpect(jsonPath("$.status").value("CONFIRMED"));
    }

    @Test
    void getById_existant_renvoie200() throws Exception {
        when(orderService.getOrder(7L)).thenReturn(order(7L, "a@b.fr"));

        mockMvc.perform(get("/api/orders/7"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.customerEmail").value("a@b.fr"));
    }

    @Test
    void getById_inexistant_renvoie404EnJson() throws Exception {
        when(orderService.getOrder(99L)).thenThrow(new OrderNotFoundException(99L));

        mockMvc.perform(get("/api/orders/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Commande non trouvée : 99"));
    }

    @Test
    void getOrders_parEmail_renvoieLaListe() throws Exception {
        when(orderService.getOrders("a@b.fr")).thenReturn(List.of(order(1L, "a@b.fr"), order(2L, "a@b.fr")));

        mockMvc.perform(get("/api/orders").param("email", "a@b.fr"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }
}
