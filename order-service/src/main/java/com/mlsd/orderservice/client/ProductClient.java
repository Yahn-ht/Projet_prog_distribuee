package com.mlsd.orderservice.client;

import com.mlsd.grpc.product.DecreaseStockReply;
import com.mlsd.grpc.product.DecreaseStockRequest;
import com.mlsd.grpc.product.ProductGrpcGrpc;
import com.mlsd.grpc.product.ProductIdRequest;
import com.mlsd.grpc.product.ProductReply;
import net.devh.boot.grpc.client.inject.GrpcClient;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.concurrent.TimeUnit;

/**
 * Client gRPC vers product-service. Les classes gRPC générées restent ici :
 * le reste de order-service ne voit que ProductInfo et StockResult.
 */
@Component
public class ProductClient {

    /** Au-delà, l'appel échoue avec DEADLINE_EXCEEDED au lieu de bloquer la requête HTTP. */
    static final long DEADLINE_SECONDS = 3;

    @GrpcClient("product")
    private ProductGrpcGrpc.ProductGrpcBlockingStub stub;

    public ProductClient() {}

    /** Pour les tests : stub fourni directement. */
    ProductClient(ProductGrpcGrpc.ProductGrpcBlockingStub stub) {
        this.stub = stub;
    }

    public ProductInfo getProduct(long id) {
        ProductReply reply = stub()
                .getProduct(ProductIdRequest.newBuilder().setId(id).build());
        return new ProductInfo(reply.getId(), reply.getName(), new BigDecimal(reply.getPrice()), reply.getStock());
    }

    public StockResult decreaseStock(long id, int quantity) {
        DecreaseStockReply reply = stub()
                .decreaseStock(DecreaseStockRequest.newBuilder().setId(id).setQuantity(quantity).build());
        return new StockResult(reply.getOk(), reply.getMessage(), reply.getRemainingStock());
    }

    /** Un deadline par appel (il part de maintenant, donc on ne le met pas une fois pour toutes). */
    private ProductGrpcGrpc.ProductGrpcBlockingStub stub() {
        return stub.withDeadlineAfter(DEADLINE_SECONDS, TimeUnit.SECONDS);
    }
}
