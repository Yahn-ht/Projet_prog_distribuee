package com.mlsd.orderservice.exception;

/** product-service ne répond pas (arrêté, injoignable, ou trop lent : deadline de 3 s dépassé). */
public class ProductServiceUnavailableException extends RuntimeException {

    public ProductServiceUnavailableException(Throwable cause) {
        super("product-service est indisponible, réessayez plus tard", cause);
    }
}
