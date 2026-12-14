package com.mlsd.orderservice.service;

import com.mlsd.orderservice.client.ProductClient;
import com.mlsd.orderservice.client.ProductInfo;
import com.mlsd.orderservice.client.StockResult;
import com.mlsd.orderservice.dto.OrderItemRequest;
import com.mlsd.orderservice.dto.OrderRequest;
import com.mlsd.orderservice.entity.Order;
import com.mlsd.orderservice.entity.OrderItem;
import com.mlsd.orderservice.entity.OrderStatus;
import com.mlsd.orderservice.event.OrderEventPublisher;
import com.mlsd.orderservice.exception.InsufficientStockException;
import com.mlsd.orderservice.exception.OrderNotFoundException;
import com.mlsd.orderservice.repository.OrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class OrderService {

    private final OrderRepository orderRepository;
    private final ProductClient productClient;
    private final OrderEventPublisher eventPublisher;

    public OrderService(OrderRepository orderRepository, ProductClient productClient,
                        OrderEventPublisher eventPublisher) {
        this.orderRepository = orderRepository;
        this.productClient = productClient;
        this.eventPublisher = eventPublisher;
    }

    /**
     * Passe une commande en 3 étapes :
     * 1. GetProduct pour chaque produit : on rejette la commande AVANT de toucher au stock
     *    si un produit est inconnu ou si son stock est insuffisant ;
     * 2. DecreaseStock pour chaque produit ;
     * 3. enregistrement en CONFIRMED, avec le nom et le prix copiés depuis product-service ;
     * 4. publication de ORDER_CREATED sur Redis (après le commit).
     * Limite connue : si DecreaseStock échoue au 2e produit (commande concurrente), le stock du 1er
     * reste décrémenté. Il faudrait une compensation (pattern Saga).
     */
    @Transactional
    public Order placeOrder(OrderRequest request) {
        // Un même produit peut apparaître sur plusieurs lignes : on vérifie la quantité totale
        Map<Long, Integer> quantities = new LinkedHashMap<>();
        for (OrderItemRequest item : request.getItems()) {
            quantities.merge(item.getProductId(), item.getQuantity(), Integer::sum);
        }

        // 1. Vérification de tous les produits
        Map<Long, ProductInfo> products = new HashMap<>();
        quantities.forEach((productId, quantity) -> {
            ProductInfo product = productClient.getProduct(productId);
            if (product.stock() < quantity) {
                throw new InsufficientStockException(productId, product.stock(), quantity);
            }
            products.put(productId, product);
        });

        // 2. Baisse des stocks
        quantities.forEach((productId, quantity) -> {
            StockResult result = productClient.decreaseStock(productId, quantity);
            if (!result.ok()) {
                throw new InsufficientStockException(result.message());
            }
        });

        // 3. Enregistrement de la commande
        Order order = new Order();
        order.setCustomerEmail(request.getCustomerEmail());
        order.setOrderDate(LocalDateTime.now());
        order.setStatus(OrderStatus.CONFIRMED);

        BigDecimal total = BigDecimal.ZERO;
        for (OrderItemRequest itemReq : request.getItems()) {
            ProductInfo product = products.get(itemReq.getProductId());
            OrderItem item = new OrderItem();
            item.setProductId(itemReq.getProductId());
            item.setProductName(product.name());
            item.setUnitPrice(product.price());
            item.setQuantity(itemReq.getQuantity());
            order.addItem(item);

            total = total.add(product.price().multiply(BigDecimal.valueOf(itemReq.getQuantity())));
        }
        order.setTotalAmount(total);

        Order saved = orderRepository.save(order);

        // 4. Événement pour notification-service
        eventPublisher.publishOrderCreated(saved);
        return saved;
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
