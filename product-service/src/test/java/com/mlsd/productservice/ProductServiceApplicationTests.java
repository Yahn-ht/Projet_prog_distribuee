package com.mlsd.productservice;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = "grpc.server.port=-1") // pas de vrai port gRPC pendant les tests
class ProductServiceApplicationTests {

    @Test
    void contextLoads() {
    }

}
