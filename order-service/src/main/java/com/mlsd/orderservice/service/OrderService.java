package com.mlsd.orderservice.service;

import com.mlsd.orderservice.dto.OrderItemRequest;
import com.mlsd.orderservice.dto.OrderRequest;
import com.mlsd.orderservice.entity.Order;
import com.mlsd.orderservice.entity.OrderItem;
import com.mlsd.orderservice.entity.OrderStatus;
import com.mlsd.orderservice.exception.OrderNotFoundException;
import com.mlsd.orderservice.repository.OrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class OrderService {

    private final OrderRepository orderRepository;

    public OrderService(OrderRepository orderRepository) {
        this.orderRepository = orderRepository;
    }

    /**
     * Version squelette (T1.7) : la commande est enregistrée sans contacter product-service.
     * Prix à 0, nom de produit vide et statut PENDING.
     * TODO T2.4 : récupérer le produit et décrémenter le stock via gRPC, puis passer en CONFIRMED.
     */
    @Transactional
    public Order placeOrder(OrderRequest request) {
        Order order = new Order();
        order.setCustomerEmail(request.getCustomerEmail());
        order.setOrderDate(LocalDateTime.now());
        order.setStatus(OrderStatus.PENDING);

        BigDecimal total = BigDecimal.ZERO;
        for (OrderItemRequest itemReq : request.getItems()) {
            OrderItem item = new OrderItem();
            item.setProductId(itemReq.getProductId());
            item.setQuantity(itemReq.getQuantity());
            item.setUnitPrice(BigDecimal.ZERO);
            order.addItem(item);

            total = total.add(item.getUnitPrice().multiply(BigDecimal.valueOf(itemReq.getQuantity())));
        }
        order.setTotalAmount(total);

        return orderRepository.save(order);
    }

    public Order getOrder(Long id) {
        return orderRepository.findById(id)
                .orElseThrow(() -> new OrderNotFoundException(id));
    }

    public List<Order> getOrders(String email) {
        return email == null || email.isBlank()
                ? orderRepository.findAll()
                : orderRepository.findByCustomerEmail(email);
    }
}
