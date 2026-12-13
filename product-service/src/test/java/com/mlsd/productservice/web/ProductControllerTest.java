package com.mlsd.productservice.web;

import com.mlsd.productservice.entity.Product;
import com.mlsd.productservice.exception.ApiExceptionHandler;
import com.mlsd.productservice.exception.ProductNotFoundException;
import com.mlsd.productservice.service.ProductService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Tests du controller en MockMvc "standalone" : indépendant de la version de Spring Boot.
 */
class ProductControllerTest {

    private ProductService productService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        productService = mock(ProductService.class);
        mockMvc = MockMvcBuilders.standaloneSetup(new ProductController(productService))
                .setControllerAdvice(new ApiExceptionHandler())
                .build();
    }

    private static Product product(Long id, String name) {
        Product p = new Product(name, "desc", new BigDecimal("10.00"), 5);
        p.setId(id);
        return p;
    }

    @Test
    void getAll_renvoieLaListe() throws Exception {
        when(productService.getAllProducts()).thenReturn(List.of(product(1L, "Clavier"), product(2L, "Souris")));

        mockMvc.perform(get("/api/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].name").value("Clavier"));
    }

    @Test
    void getById_existant_renvoie200() throws Exception {
        when(productService.getProductById(1L)).thenReturn(product(1L, "Clavier"));

        mockMvc.perform(get("/api/products/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.name").value("Clavier"));
    }

    @Test
    void getById_inexistant_renvoie404EnJson() throws Exception {
        when(productService.getProductById(99L)).thenThrow(new ProductNotFoundException(99L));

        mockMvc.perform(get("/api/products/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Produit non trouvé : 99"));
    }

    @Test
    void create_renvoie201AvecLocation() throws Exception {
        when(productService.createProduct(any(Product.class))).thenReturn(product(4L, "Casque"));

        mockMvc.perform(post("/api/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Casque\",\"description\":\"desc\",\"price\":10.00,\"stock\":5}"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/products/4"))
                .andExpect(jsonPath("$.id").value(4));
    }

    @Test
    void update_existant_renvoie200() throws Exception {
        when(productService.updateProduct(eq(1L), any(Product.class))).thenReturn(product(1L, "Clavier v2"));

        mockMvc.perform(put("/api/products/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Clavier v2\",\"description\":\"desc\",\"price\":10.00,\"stock\":5}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Clavier v2"));
    }

    @Test
    void update_inexistant_renvoie404() throws Exception {
        when(productService.updateProduct(eq(99L), any(Product.class))).thenThrow(new ProductNotFoundException(99L));

        mockMvc.perform(put("/api/products/99")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"x\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void delete_existant_renvoie204() throws Exception {
        mockMvc.perform(delete("/api/products/1"))
                .andExpect(status().isNoContent());

        verify(productService).deleteProduct(1L);
    }

    @Test
    void delete_inexistant_renvoie404() throws Exception {
        doThrow(new ProductNotFoundException(99L)).when(productService).deleteProduct(99L);

        mockMvc.perform(delete("/api/products/99"))
                .andExpect(status().isNotFound());
    }
}
