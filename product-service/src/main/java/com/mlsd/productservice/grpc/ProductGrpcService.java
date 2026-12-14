package com.mlsd.productservice.grpc;

import com.mlsd.grpc.product.DecreaseStockReply;
import com.mlsd.grpc.product.DecreaseStockRequest;
import com.mlsd.grpc.product.ProductGrpcGrpc;
import com.mlsd.grpc.product.ProductIdRequest;
import com.mlsd.grpc.product.ProductReply;
import com.mlsd.productservice.entity.Product;
import com.mlsd.productservice.exception.ProductNotFoundException;
import com.mlsd.productservice.service.ProductService;
import com.mlsd.productservice.service.StockDecrease;
import io.grpc.Status;
import io.grpc.stub.StreamObserver;
import net.devh.boot.grpc.server.service.GrpcService;

/**
 * Serveur gRPC (port 9090) appelé par order-service.
 * Traduit les appels gRPC vers ProductService, et les exceptions métier en statuts gRPC.
 */
@GrpcService
public class ProductGrpcService extends ProductGrpcGrpc.ProductGrpcImplBase {

    private final ProductService productService;

    public ProductGrpcService(ProductService productService) {
        this.productService = productService;
    }

    @Override
    public void getProduct(ProductIdRequest request, StreamObserver<ProductReply> responseObserver) {
        try {
            Product product = productService.getProductById(request.getId());
            responseObserver.onNext(ProductReply.newBuilder()
                    .setId(product.getId())
                    .setName(product.getName() == null ? "" : product.getName())
                    .setPrice(product.getPrice() == null ? "0" : product.getPrice().toPlainString())
                    .setStock(product.getStock() == null ? 0 : product.getStock())
                    .build());
            responseObserver.onCompleted();
        } catch (ProductNotFoundException e) {
            responseObserver.onError(Status.NOT_FOUND.withDescription(e.getMessage()).asRuntimeException());
        }
    }

    @Override
    public void decreaseStock(DecreaseStockRequest request, StreamObserver<DecreaseStockReply> responseObserver) {
        try {
            StockDecrease result = productService.decreaseStock(request.getId(), request.getQuantity());
            responseObserver.onNext(DecreaseStockReply.newBuilder()
                    .setOk(result.ok())
                    .setMessage(result.message())
                    .setRemainingStock(result.remainingStock())
                    .build());
            responseObserver.onCompleted();
        } catch (ProductNotFoundException e) {
            responseObserver.onError(Status.NOT_FOUND.withDescription(e.getMessage()).asRuntimeException());
        } catch (IllegalArgumentException e) {
            responseObserver.onError(Status.INVALID_ARGUMENT.withDescription(e.getMessage()).asRuntimeException());
        }
    }
}
