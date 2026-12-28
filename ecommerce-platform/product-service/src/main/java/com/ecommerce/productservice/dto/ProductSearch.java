package com.ecommerce.productservice.dto;

import com.ecommerce.productservice.model.Category;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

// The query parameters of GET /api/products (ADR-024). All are optional; the filters that are set must all match.
public record ProductSearch(
        @Size(max = 100) String q,
        Category category,
        @PositiveOrZero Double minPrice,
        @PositiveOrZero Double maxPrice,
        String userId,
        @Pattern(regexp = "newest|priceAsc|priceDesc", message = "must be newest, priceAsc or priceDesc") String sort,
        @PositiveOrZero Integer page,
        @Min(1) @Max(100) Integer size) {

    public ProductSearch {
        sort = sort == null ? "newest" : sort;
        page = page == null ? 0 : page;
        size = size == null ? 12 : size;
    }

    @AssertTrue(message = "minPrice must not be greater than maxPrice")
    public boolean isPriceRange() {
        return minPrice == null || maxPrice == null || minPrice <= maxPrice;
    }
}
