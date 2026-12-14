package com.mlsd.orderservice.client;

/** Réponse de product-service à une baisse de stock. Si ok vaut false, rien n'a été modifié. */
public record StockResult(boolean ok, String message, int remainingStock) {
}
