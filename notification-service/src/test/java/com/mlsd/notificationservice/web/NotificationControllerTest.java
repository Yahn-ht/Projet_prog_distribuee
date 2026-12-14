package com.mlsd.notificationservice.web;

import com.mlsd.notificationservice.entity.Notification;
import com.mlsd.notificationservice.exception.ApiExceptionHandler;
import com.mlsd.notificationservice.repository.NotificationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Tests du controller en MockMvc "standalone" (indépendant des annotations de test Spring Boot).
 */
class NotificationControllerTest {

    private NotificationRepository repository;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        repository = mock(NotificationRepository.class);
        mockMvc = MockMvcBuilders.standaloneSetup(new NotificationController(repository))
                .setControllerAdvice(new ApiExceptionHandler())
                .build();
    }

    private static Notification notification(Long id, String email) {
        Notification n = new Notification(10L + id, email, "Commande #" + (10 + id) + " confirmée (5.00 €)",
                LocalDateTime.of(2026, 12, 20, 10, 0));
        n.setId(id);
        return n;
    }

    @Test
    void getNotifications_sansEmail_renvoieTout() throws Exception {
        when(repository.findAllByOrderByIdDesc())
                .thenReturn(List.of(notification(2L, "b@b.fr"), notification(1L, "a@b.fr")));

        mockMvc.perform(get("/api/notifications"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(2))
                .andExpect(jsonPath("$[1].message").value("Commande #11 confirmée (5.00 €)"));
    }

    @Test
    void getNotifications_avecEmail_filtre() throws Exception {
        when(repository.findByEmailOrderByIdDesc("a@b.fr")).thenReturn(List.of(notification(1L, "a@b.fr")));

        mockMvc.perform(get("/api/notifications").param("email", "a@b.fr"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].email").value("a@b.fr"));
        verify(repository, never()).findAllByOrderByIdDesc();
    }

    @Test
    void getById_existant_renvoie200() throws Exception {
        when(repository.findById(1L)).thenReturn(Optional.of(notification(1L, "a@b.fr")));

        mockMvc.perform(get("/api/notifications/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orderId").value(11));
    }

    @Test
    void getById_inexistant_renvoie404EnJson() throws Exception {
        when(repository.findById(99L)).thenReturn(Optional.empty());

        mockMvc.perform(get("/api/notifications/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("Notification non trouvée : 99"))
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void getById_idNonNumerique_renvoie400() throws Exception {
        mockMvc.perform(get("/api/notifications/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }
}
