package com.ecommerce.productservice.repository;

import com.ecommerce.productservice.dto.ProductSearch;
import com.ecommerce.productservice.model.Product;
import org.springframework.data.domain.Page;

import java.util.Optional;

// The product search, and single-document atomic updates: imageUrls changes through Kafka events while a seller may edit the product,
// so neither side rewrites the whole document (that could drop an image URL added in between).
public interface ProductRepositoryCustom {

    Page<Product> search(ProductSearch search);

    // Writes name, description, price, quantity and category only; empty if the product is gone
    Optional<Product> updateDetails(Product product);

    // $addToSet / $pull on imageUrls; false if no product has that id
    boolean addImageUrl(String productId, String url);

    boolean removeImageUrl(String productId, String url);
}
