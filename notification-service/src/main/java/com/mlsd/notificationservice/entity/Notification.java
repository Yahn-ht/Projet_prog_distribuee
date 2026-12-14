package com.mlsd.notificationservice.entity;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/** Notification enregistrée à la réception d'un événement de commande. */
@Entity
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long orderId;
    private String email;
    private String message;
    private LocalDateTime receivedAt;

    public Notification() {}

    public Notification(Long orderId, String email, String message, LocalDateTime receivedAt) {
        this.orderId = orderId;
        this.email = email;
        this.message = message;
        this.receivedAt = receivedAt;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getOrderId() { return orderId; }
    public void setOrderId(Long orderId) { this.orderId = orderId; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }

    public LocalDateTime getReceivedAt() { return receivedAt; }
    public void setReceivedAt(LocalDateTime receivedAt) { this.receivedAt = receivedAt; }
}
