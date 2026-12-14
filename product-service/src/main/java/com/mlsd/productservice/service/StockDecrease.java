package com.mlsd.productservice.service;

/**
 * Résultat d'une demande de baisse de stock.
 * Si ok vaut false, le stock n'a pas été modifié.
 */
public record StockDecrease(boolean ok, String message, int remainingStock) {
}
