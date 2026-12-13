package com.mlsd.orderservice.exception;

public class OrderNotFoundException extends RuntimeException {

    public OrderNotFoundException(Long id) {
        super("Commande non trouvée : " + id);
    }
}
