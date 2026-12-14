package com.mlsd.orderservice.client;

import com.mlsd.grpc.product.DecreaseStockReply;
import com.mlsd.grpc.product.DecreaseStockRequest;
import com.mlsd.grpc.product.ProductGrpcGrpc;
import com.mlsd.grpc.product.ProductIdRequest;
import com.mlsd.grpc.product.ProductReply;
import com.mlsd.orderservice.exception.ProductNotFoundException;
import com.mlsd.orderservice.exception.ProductServiceUnavailableException;
import io.grpc.Status;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class ProductClientTest {

    private ProductGrpcGrpc.ProductGrpcBlockingStub stub;
    private ProductClient client;

    @BeforeEach
    void setUp() {
        stub = mock(ProductGrpcGrpc.ProductGrpcBlockingStub.class);
        when(stub.withDeadlineAfter(anyLong(), any(TimeUnit.class))).thenReturn(stub);
        client = new ProductClient(stub);
    }

    @Test
    void getProduct_convertitLaReponseEtPoseUnDeadlineDe3s() {
        when(stub.getProduct(ProductIdRequest.newBuilder().setId(1L).build()))
                .thenReturn(ProductReply.newBuilder().setId(1L).setName("Clavier").setPrice("89.99").setStock(15).build());

        ProductInfo product = client.getProduct(1L);

        assertThat(product.name()).isEqualTo("Clavier");
        assertThat(product.price()).isEqualByComparingTo(new BigDecimal("89.99"));
        assertThat(product.stock()).isEqualTo(15);
        verify(stub).withDeadlineAfter(3, TimeUnit.SECONDS);
    }

    @Test
    void decreaseStock_convertitLaReponseEtPoseUnDeadlineDe3s() {
        when(stub.decreaseStock(DecreaseStockRequest.newBuilder().setId(1L).setQuantity(2).build()))
                .thenReturn(DecreaseStockReply.newBuilder().setOk(true).setMessage("ok").setRemainingStock(13).build());

        StockResult result = client.decreaseStock(1L, 2);

        assertThat(result.ok()).isTrue();
        assertThat(result.remainingStock()).isEqualTo(13);
        verify(stub).withDeadlineAfter(3, TimeUnit.SECONDS);
    }

    @Test
    void notFound_devientProductNotFoundException() {
        when(stub.getProduct(any())).thenThrow(Status.NOT_FOUND.asRuntimeException());

        assertThatThrownBy(() -> client.getProduct(99L))
                .isInstanceOf(ProductNotFoundException.class)
                .hasMessage("Produit non trouvé : 99");
    }

    @Test
    void unavailableEtDeadline_deviennentProductServiceUnavailable() {
        when(stub.getProduct(any())).thenThrow(Status.UNAVAILABLE.asRuntimeException());
        assertThatThrownBy(() -> client.getProduct(1L)).isInstanceOf(ProductServiceUnavailableException.class);

        when(stub.decreaseStock(any())).thenThrow(Status.DEADLINE_EXCEEDED.asRuntimeException());
        assertThatThrownBy(() -> client.decreaseStock(1L, 1)).isInstanceOf(ProductServiceUnavailableException.class);
    }
}
