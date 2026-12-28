package com.ecommerce.productservice.repository;

import com.ecommerce.productservice.dto.ProductSearch;
import com.ecommerce.productservice.model.Category;
import com.ecommerce.productservice.model.Product;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

// Picked up by Spring Data as the implementation of ProductRepositoryCustom (the "Impl" suffix)
public class ProductRepositoryImpl implements ProductRepositoryCustom {

    private static final String ID = "_id";
    private static final String PRICE = "price";
    private static final String CATEGORY = "category";

    private final MongoTemplate mongoTemplate;

    public ProductRepositoryImpl(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    @Override
    public Page<Product> search(ProductSearch search) {
        List<Criteria> filters = new ArrayList<>();
        if (search.userId() != null) {
            filters.add(Criteria.where("userId").is(search.userId()));
        }
        if (search.category() == Category.OTHER) {
            // Products saved before categories existed have none and count as OTHER
            filters.add(Criteria.where(CATEGORY).in(Category.OTHER, null));
        } else if (search.category() != null) {
            filters.add(Criteria.where(CATEGORY).is(search.category()));
        }
        if (search.minPrice() != null) {
            filters.add(Criteria.where(PRICE).gte(search.minPrice()));
        }
        if (search.maxPrice() != null) {
            filters.add(Criteria.where(PRICE).lte(search.maxPrice()));
        }
        if (search.q() != null) {
            // Every word must appear in the name or the description, also as part of a longer word.
            // quote(): the text is searched as typed, never run as a regular expression.
            for (String word : search.q().trim().split("\\s+")) {
                String pattern = Pattern.quote(word);
                filters.add(new Criteria().orOperator(Criteria.where("name").regex(pattern, "i"),
                        Criteria.where("description").regex(pattern, "i")));
            }
        }
        Query query = filters.isEmpty() ? new Query() : new Query(new Criteria().andOperator(filters));
        long total = mongoTemplate.count(query, Product.class);

        Pageable page = PageRequest.of(search.page(), search.size(), sortOf(search.sort()));
        return new PageImpl<>(mongoTemplate.find(query.with(page), Product.class), page, total);
    }

    // The id contains the creation time. It is also the tie-breaker for equal prices, so that a product never shows up
    // on two pages.
    private static Sort sortOf(String sort) {
        return switch (sort) {
            case "priceAsc" -> Sort.by(Sort.Direction.ASC, PRICE, ID);
            case "priceDesc" -> Sort.by(Sort.Direction.DESC, PRICE, ID);
            default -> Sort.by(Sort.Direction.DESC, ID);
        };
    }

    @Override
    public Optional<Product> updateDetails(Product product) {
        Update update = new Update()
                .set("name", product.getName())
                .set("description", product.getDescription())
                .set(PRICE, product.getPrice())
                .set("quantity", product.getQuantity())
                .set(CATEGORY, product.getCategory());
        return Optional.ofNullable(mongoTemplate.findAndModify(byId(product.getId()), update,
                FindAndModifyOptions.options().returnNew(true), Product.class));
    }

    @Override
    public boolean addImageUrl(String productId, String url) {
        return mongoTemplate.updateFirst(byId(productId), new Update().addToSet("imageUrls", url), Product.class)
                .getMatchedCount() > 0;
    }

    @Override
    public boolean removeImageUrl(String productId, String url) {
        return mongoTemplate.updateFirst(byId(productId), new Update().pull("imageUrls", url), Product.class)
                .getMatchedCount() > 0;
    }

    private static Query byId(String id) {
        return Query.query(Criteria.where(ID).is(id));
    }
}
