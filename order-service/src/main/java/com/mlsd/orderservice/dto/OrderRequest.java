package com.mlsd.orderservice.dto;

import java.util.ArrayList;
import java.util.List;

public class OrderRequest {
    private String customerEmail;
    private List<OrderItemRequest> items = new ArrayList<>();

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
