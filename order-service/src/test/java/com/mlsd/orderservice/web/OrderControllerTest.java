package com.mlsd.orderservice.web;

import com.mlsd.orderservice.dto.OrderRequest;
import com.mlsd.orderservice.entity.Order;
import com.mlsd.orderservice.entity.OrderStatus;
import com.mlsd.orderservice.exception.ApiExceptionHandler;
import com.mlsd.orderservice.exception.InsufficientStockException;
import com.mlsd.orderservice.exception.OrderNotFoundException;
import com.mlsd.orderservice.exception.ProductNotFoundException;
import com.mlsd.orderservice.exception.ProductServiceUnavailableException;
import io.grpc.Status;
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

    private static final String VALID_ORDER = "{\"customerEmail\":\"a@b.fr\",\"items\":[{\"productId\":1,\"quantity\":2}]}";

    private org.springframework.test.web.servlet.ResultActions postOrder(String json) throws Exception {
        return mockMvc.perform(post("/api/orders").contentType(MediaType.APPLICATION_JSON).content(json));
    }

    @Test
    void placeOrder_emailInvalide_renvoie400() throws Exception {
        postOrder("{\"customerEmail\":\"pas-un-email\",\"items\":[{\"productId\":1,\"quantity\":2}]}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("l'email n'est pas valide"));
        verifyNoInteractions(orderService);
    }

    @Test
    void placeOrder_sansArticle_renvoie400() throws Exception {
        postOrder("{\"customerEmail\":\"a@b.fr\",\"items\":[]}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("la commande doit contenir au moins un article"));
    }

    @Test
    void placeOrder_quantiteNulle_renvoie400() throws Exception {
        postOrder("{\"customerEmail\":\"a@b.fr\",\"items\":[{\"productId\":1,\"quantity\":0}]}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("la quantité doit être supérieure à 0"));
    }

    @Test
    void placeOrder_jsonIllisible_renvoie400() throws Exception {
        postOrder("{pas du json")
                .andExpect(status().isBadRequest());
    }

    @Test
    void placeOrder_produitInconnu_renvoie404() throws Exception {
        when(orderService.placeOrder(any(OrderRequest.class))).thenThrow(new ProductNotFoundException(1L));

        postOrder(VALID_ORDER)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("Produit non trouvé : 1"));
    }

    @Test
    void placeOrder_stockInsuffisant_renvoie409() throws Exception {
        when(orderService.placeOrder(any(OrderRequest.class))).thenThrow(new InsufficientStockException(1L, 1, 2));

        postOrder(VALID_ORDER)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("Stock insuffisant pour le produit 1 : 1 disponible(s), 2 demandé(s)"));
    }

    @Test
    void placeOrder_productServiceIndisponible_renvoie503() throws Exception {
        when(orderService.placeOrder(any(OrderRequest.class)))
                .thenThrow(new ProductServiceUnavailableException(Status.UNAVAILABLE.asRuntimeException()));

        postOrder(VALID_ORDER)
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.status").value(503));
    }
}
