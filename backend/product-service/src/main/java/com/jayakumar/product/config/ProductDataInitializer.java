package com.jayakumar.product.config;

import com.jayakumar.product.entity.Product;
import com.jayakumar.product.repository.ProductRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.math.BigDecimal;

@Configuration
public class ProductDataInitializer {

    @Bean
    CommandLineRunner initializeProducts(ProductRepository productRepository) {
        return args -> {
            createIfMissing(
                    productRepository,
                    "Dell Laptop",
                    "Core i7 Laptop",
                    "75000.00",
                    "Electronics"
            );

            createIfMissing(
                    productRepository,
                    "Lenovo Laptop",
                    "Core i5 Laptop",
                    "55000.00",
                    "Electronics"
            );
        };
    }

    private void createIfMissing(
            ProductRepository repository,
            String name,
            String description,
            String price,
            String category) {

        if (repository.findByNameIgnoreCase(name).isPresent()) {
            return;
        }

        Product product = new Product();
        product.setName(name);
        product.setDescription(description);
        product.setPrice(new BigDecimal(price));
        product.setCategory(category);

        repository.save(product);
    }
}