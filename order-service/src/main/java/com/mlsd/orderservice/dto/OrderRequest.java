package com.mlsd.orderservice.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

import java.util.ArrayList;
import java.util.List;

public class OrderRequest {
    @NotBlank(message = "l'email est obligatoire")
    @Email(message = "l'email n'est pas valide")
    private String customerEmail;

    @NotEmpty(message = "la commande doit contenir au moins un article")
    private List<@Valid OrderItemRequest> items = new ArrayList<>();

    public OrderRequest() {}

    public OrderRequest(String customerEmail, List<OrderItemRequest> items) {
        this.customerEmail = customerEmail;
        this.items = items;
    }

    public String getCustomerEmail() { return customerEmail; }
    public void setCustomerEmail(String customerEmail) { this.customerEmail = customerEmail; }

    public List<OrderItemRequest> getItems() { return items; }
    public void setItems(List<OrderItemRequest> items) { this.items = items; }
}
