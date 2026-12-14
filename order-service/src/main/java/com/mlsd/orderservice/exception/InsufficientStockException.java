package com.mlsd.orderservice.exception;

public class InsufficientStockException extends RuntimeException {

    public InsufficientStockException(long productId, int available, int requested) {
        this("Stock insuffisant pour le produit " + productId + " : "
                + available + " disponible(s), " + requested + " demandé(s)");
    }

    public InsufficientStockException(String message) {
        super(message);
    }
}
