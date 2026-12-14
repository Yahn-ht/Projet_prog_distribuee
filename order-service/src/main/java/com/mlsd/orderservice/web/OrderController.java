package com.mlsd.orderservice.web;

import com.mlsd.orderservice.dto.OrderRequest;
import com.mlsd.orderservice.entity.Order;
import com.mlsd.orderservice.service.OrderService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping
    public ResponseEntity<Order> placeOrder(@Valid @RequestBody OrderRequest request) {
        Order order = orderService.placeOrder(request);
        return ResponseEntity.created(URI.create("/api/orders/" + order.getId())).body(order);
    }

    @GetMapping("/{id}")
    public Order getById(@PathVariable Long id) {
        return orderService.getOrder(id);
    }

    /** GET /api/orders : toutes les commandes ; GET /api/orders?email=x : celles d'un client. */
    @GetMapping
    public List<Order> getOrders(@RequestParam(required = false) String email) {
        return orderService.getOrders(email);
    }
}
