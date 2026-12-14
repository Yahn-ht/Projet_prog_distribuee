package com.mlsd.orderservice.exception;

public class ProductNotFoundException extends RuntimeException {

    public ProductNotFoundException(long productId) {
        super("Produit non trouvé : " + productId);
    }
}
