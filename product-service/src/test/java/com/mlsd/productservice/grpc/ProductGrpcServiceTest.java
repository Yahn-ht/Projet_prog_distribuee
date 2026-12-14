package com.mlsd.productservice.grpc;

import com.mlsd.grpc.product.DecreaseStockReply;
import com.mlsd.grpc.product.DecreaseStockRequest;
import com.mlsd.grpc.product.ProductIdRequest;
import com.mlsd.grpc.product.ProductReply;
import com.mlsd.productservice.entity.Product;
import com.mlsd.productservice.repository.ProductRepository;
import com.mlsd.productservice.service.ProductService;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import io.grpc.stub.StreamObserver;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Tests unitaires du serveur gRPC : vrai ProductService, repository mocké.
 */
class ProductGrpcServiceTest {

    private ProductRepository repository;
    private ProductGrpcService grpcService;

    @BeforeEach
    void setUp() {
        repository = mock(ProductRepository.class);
        grpcService = new ProductGrpcService(new ProductService(repository));
    }

    private static Product product(long id, int stock) {
        Product p = new Product("Clavier", "desc", new BigDecimal("89.99"), stock);
        p.setId(id);
        return p;
    }

    @SuppressWarnings("unchecked")
    private static <T> StreamObserver<T> observer() {
        return mock(StreamObserver.class);
    }

    private static Status.Code errorCode(StreamObserver<?> observer) {
        ArgumentCaptor<Throwable> captor = ArgumentCaptor.forClass(Throwable.class);
        verify(observer).onError(captor.capture());
        assertThat(captor.getValue()).isInstanceOf(StatusRuntimeException.class);
        return ((StatusRuntimeException) captor.getValue()).getStatus().getCode();
    }

    @Test
    void getProduct_existant_renvoieLeProduitAvecLePrixExact() {
        when(repository.findById(1L)).thenReturn(Optional.of(product(1L, 15)));
        StreamObserver<ProductReply> observer = observer();

        grpcService.getProduct(ProductIdRequest.newBuilder().setId(1L).build(), observer);

        ArgumentCaptor<ProductReply> reply = ArgumentCaptor.forClass(ProductReply.class);
        verify(observer).onNext(reply.capture());
        verify(observer).onCompleted();
        assertThat(reply.getValue().getName()).isEqualTo("Clavier");
        assertThat(reply.getValue().getPrice()).isEqualTo("89.99");
        assertThat(reply.getValue().getStock()).isEqualTo(15);
    }

    @Test
    void getProduct_inconnu_renvoieNotFound() {
        when(repository.findById(99L)).thenReturn(Optional.empty());
        StreamObserver<ProductReply> observer = observer();

        grpcService.getProduct(ProductIdRequest.newBuilder().setId(99L).build(), observer);

        assertThat(errorCode(observer)).isEqualTo(Status.Code.NOT_FOUND);
        verify(observer, never()).onNext(any());
    }

    @Test
    void decreaseStock_stockSuffisant_baisseLeStock() {
        Product p = product(1L, 15);
        when(repository.findByIdForUpdate(1L)).thenReturn(Optional.of(p));
        StreamObserver<DecreaseStockReply> observer = observer();

        grpcService.decreaseStock(DecreaseStockRequest.newBuilder().setId(1L).setQuantity(4).build(), observer);

        ArgumentCaptor<DecreaseStockReply> reply = ArgumentCaptor.forClass(DecreaseStockReply.class);
        verify(observer).onNext(reply.capture());
        assertThat(reply.getValue().getOk()).isTrue();
        assertThat(reply.getValue().getRemainingStock()).isEqualTo(11);
        assertThat(p.getStock()).isEqualTo(11);
        verify(repository).save(p);
    }

    @Test
    void decreaseStock_stockInsuffisant_neModifieRien() {
        Product p = product(1L, 3);
        when(repository.findByIdForUpdate(1L)).thenReturn(Optional.of(p));
        StreamObserver<DecreaseStockReply> observer = observer();

        grpcService.decreaseStock(DecreaseStockRequest.newBuilder().setId(1L).setQuantity(4).build(), observer);

        ArgumentCaptor<DecreaseStockReply> reply = ArgumentCaptor.forClass(DecreaseStockReply.class);
        verify(observer).onNext(reply.capture());
        assertThat(reply.getValue().getOk()).isFalse();
        assertThat(reply.getValue().getRemainingStock()).isEqualTo(3);
        assertThat(p.getStock()).isEqualTo(3);
        verify(repository, never()).save(any());
    }

    @Test
    void decreaseStock_produitInconnu_renvoieNotFound() {
        when(repository.findByIdForUpdate(99L)).thenReturn(Optional.empty());
        StreamObserver<DecreaseStockReply> observer = observer();

        grpcService.decreaseStock(DecreaseStockRequest.newBuilder().setId(99L).setQuantity(1).build(), observer);

        assertThat(errorCode(observer)).isEqualTo(Status.Code.NOT_FOUND);
    }

    @Test
    void decreaseStock_quantiteNulle_renvoieInvalidArgument() {
        StreamObserver<DecreaseStockReply> observer = observer();

        grpcService.decreaseStock(DecreaseStockRequest.newBuilder().setId(1L).setQuantity(0).build(), observer);

        assertThat(errorCode(observer)).isEqualTo(Status.Code.INVALID_ARGUMENT);
        verifyNoInteractions(repository);
    }
}
