package com.mlsd.orderservice.entity;

public enum OrderStatus {
    /** Commande enregistrée, stock pas encore vérifié (avant le branchement gRPC, T2.4). */
    PENDING,
    /** Stock vérifié et décrémenté par product-service. */
    CONFIRMED,
    CANCELLED
}
