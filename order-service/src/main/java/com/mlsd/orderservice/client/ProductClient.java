package com.mlsd.orderservice.client;

import com.mlsd.grpc.product.DecreaseStockReply;
import com.mlsd.grpc.product.DecreaseStockRequest;
import com.mlsd.grpc.product.ProductGrpcGrpc;
import com.mlsd.grpc.product.ProductIdRequest;
import com.mlsd.grpc.product.ProductReply;
import com.mlsd.orderservice.exception.ProductNotFoundException;
import com.mlsd.orderservice.exception.ProductServiceUnavailableException;
import io.grpc.StatusRuntimeException;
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
        try {
            ProductReply reply = stub()
                    .getProduct(ProductIdRequest.newBuilder().setId(id).build());
            return new ProductInfo(reply.getId(), reply.getName(), new BigDecimal(reply.getPrice()), reply.getStock());
        } catch (StatusRuntimeException e) {
            throw translate(e, id);
        }
    }

    public StockResult decreaseStock(long id, int quantity) {
        try {
            DecreaseStockReply reply = stub()
                    .decreaseStock(DecreaseStockRequest.newBuilder().setId(id).setQuantity(quantity).build());
            return new StockResult(reply.getOk(), reply.getMessage(), reply.getRemainingStock());
        } catch (StatusRuntimeException e) {
            throw translate(e, id);
        }
    }

    /** Statut gRPC -> exception métier, pour que le controller renvoie le bon code HTTP. */
    private static RuntimeException translate(StatusRuntimeException e, long productId) {
        return switch (e.getStatus().getCode()) {
            case NOT_FOUND -> new ProductNotFoundException(productId);
            case UNAVAILABLE, DEADLINE_EXCEEDED -> new ProductServiceUnavailableException(e);
            default -> e;
        };
    }

    /** Un deadline par appel (il part de maintenant, donc on ne le met pas une fois pour toutes). */
    private ProductGrpcGrpc.ProductGrpcBlockingStub stub() {
        return stub.withDeadlineAfter(DEADLINE_SECONDS, TimeUnit.SECONDS);
    }
}
