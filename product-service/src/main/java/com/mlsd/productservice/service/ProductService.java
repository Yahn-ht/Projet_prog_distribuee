package com.mlsd.productservice.service;

import com.mlsd.productservice.entity.Product;
import com.mlsd.productservice.exception.ProductNotFoundException;
import com.mlsd.productservice.repository.ProductRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ProductService {

    private final ProductRepository productRepository;

    public ProductService(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    public List<Product> getAllProducts() {
        return productRepository.findAll();
    }

    public Product getProductById(Long id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new ProductNotFoundException(id));
    }

    public Product createProduct(Product product) {
        product.setId(null); // l'id est toujours généré par la base
        return productRepository.save(product);
    }

    @Transactional
    public Product updateProduct(Long id, Product data) {
        Product product = getProductById(id);
        product.setName(data.getName());
        product.setDescription(data.getDescription());
        product.setPrice(data.getPrice());
        product.setStock(data.getStock());
        return productRepository.save(product);
    }

    /**
     * Baisse le stock d'un produit (appelé par order-service via gRPC).
     * Si le stock est insuffisant, rien n'est modifié et ok vaut false.
     */
    @Transactional
    public StockDecrease decreaseStock(Long id, int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("La quantité doit être positive : " + quantity);
        }
        Product product = productRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ProductNotFoundException(id));

        int stock = product.getStock() == null ? 0 : product.getStock();
        if (stock < quantity) {
            return new StockDecrease(false,
                    "Stock insuffisant pour le produit " + id + " : " + stock + " disponible(s), " + quantity + " demandé(s)",
                    stock);
        }
        product.setStock(stock - quantity);
        productRepository.save(product);
        return new StockDecrease(true, "Stock mis à jour", stock - quantity);
    }

    public void deleteProduct(Long id) {
        if (!productRepository.existsById(id)) {
            throw new ProductNotFoundException(id);
        }
        productRepository.deleteById(id);
    }
}
