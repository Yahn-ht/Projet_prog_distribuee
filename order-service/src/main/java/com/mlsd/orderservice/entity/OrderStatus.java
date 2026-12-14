package com.mlsd.orderservice.entity;

public enum OrderStatus {
    /** Commande enregistrée, stock pas encore vérifié (n'est plus utilisé depuis le branchement gRPC). */
    PENDING,
    /** Stock vérifié et décrémenté par product-service. */
    CONFIRMED,
    CANCELLED
}
