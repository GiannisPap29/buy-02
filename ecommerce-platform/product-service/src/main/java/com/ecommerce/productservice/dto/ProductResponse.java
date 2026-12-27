package com.ecommerce.productservice.dto;

import com.ecommerce.productservice.model.Category;
import com.ecommerce.productservice.model.Product;

import java.util.List;

public class ProductResponse {
    private String id;
    private String name;
    private String description;
    private Double price;
    private Integer quantity;
    private Category category;
    private String userId;
    private List<String> imageUrls;

    private ProductResponse(Product product) {
        this.id = product.getId();
        this.name = product.getName();
        this.description = product.getDescription();
        this.price = product.getPrice();
        this.quantity = product.getQuantity();
        this.category = product.getCategory();
        this.userId = product.getUserId();
        this.imageUrls = product.getImageUrls() == null ? List.of() : product.getImageUrls();
    }

    public static ProductResponse from(Product product) {
        return new ProductResponse(product);
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public Double getPrice() {
        return price;
    }

    public Integer getQuantity() {
        return quantity;
    }

    public Category getCategory() {
        return category;
    }

    public String getUserId() {
        return userId;
    }

    public List<String> getImageUrls() {
        return imageUrls;
    }
}
