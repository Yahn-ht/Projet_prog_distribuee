package com.mlsd.orderservice.client;

import java.math.BigDecimal;

/** Produit tel que renvoyé par product-service. */
public record ProductInfo(long id, String name, BigDecimal price, int stock) {
}
