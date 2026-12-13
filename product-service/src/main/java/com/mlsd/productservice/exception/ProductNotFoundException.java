package com.mlsd.productservice.exception;

public class ProductNotFoundException extends RuntimeException {

    public ProductNotFoundException(Long id) {
        super("Produit non trouvé : " + id);
    }
}
