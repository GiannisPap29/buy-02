package com.ecommerce.productservice.dto;

import com.ecommerce.productservice.model.Product;
import org.springframework.data.domain.Page;

import java.util.List;

// One page of search results; total counts every match, not only this page.
public record ProductPageResponse(List<ProductResponse> items, int page, int size, long total) {

    public static ProductPageResponse from(Page<Product> products) {
        return new ProductPageResponse(products.map(ProductResponse::from).getContent(), products.getNumber(),
                products.getSize(), products.getTotalElements());
    }
}
