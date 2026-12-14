package com.mlsd.productservice.config;

import com.mlsd.productservice.entity.Product;
import com.mlsd.productservice.repository.ProductRepository;
import org.junit.jupiter.api.Test;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class DataInitializerTest {

    private final ProductRepository repository = mock(ProductRepository.class);

    @Test
    void tableVide_insereLesProduitsDeDemo() throws Exception {
        when(repository.count()).thenReturn(0L);

        new DataInitializer().initDatabase(repository).run();

        verify(repository, times(3)).save(any(Product.class));
    }

    @Test
    void tableDejaRemplie_nInsereRien() throws Exception {
        when(repository.count()).thenReturn(3L);

        new DataInitializer().initDatabase(repository).run();

        verify(repository, never()).save(any());
    }
}
