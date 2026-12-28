package com.ecommerce.productservice.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.util.ArrayList;
import java.util.List;

@Document(collection = "products")
// Price filter and sort, alone and inside one category (ADR-024)
@CompoundIndex(name = "price_id", def = "{'price': 1, '_id': 1}")
@CompoundIndex(name = "category_price_id", def = "{'category': 1, 'price': 1, '_id': 1}")
public class Product {
    @Id
    private String id;
    private String name;
    private String description;
    private Double price;
    private Integer quantity;
    // null for products saved before categories existed: they count as OTHER
    private Category category;
    // The owning seller (the token's "sub"); indexed for GET /api/products?userId=
    @Indexed
    private String userId;
    // URLs of the product's images (/api/media/images/{id}), in upload order; the first is the cover.
    // Kept in sync by media-service's IMAGE_UPLOADED / IMAGE_DELETED events (ADR-006), never by the API client.
    private List<String> imageUrls = new ArrayList<>();

    public Product() {
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public Double getPrice() {
        return price;
    }

    public void setPrice(Double price) {
        this.price = price;
    }

    public Integer getQuantity() {
        return quantity;
    }

    public void setQuantity(Integer quantity) {
        this.quantity = quantity;
    }

    public Category getCategory() {
        return category == null ? Category.OTHER : category;
    }

    public void setCategory(Category category) {
        this.category = category;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public List<String> getImageUrls() {
        return imageUrls;
    }

    public void setImageUrls(List<String> imageUrls) {
        this.imageUrls = imageUrls;
    }
}
