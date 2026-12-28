package com.ecommerce.orderservice.repository;

import com.ecommerce.orderservice.model.Cart;
import com.ecommerce.orderservice.model.CartItem;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Repository;

import java.time.Instant;

// Every change is one atomic update, so requests at the same time (quick clicks, two tabs) can't undo each other.
@Repository
public class CartRepository {

    private static final String ITEMS = "items";
    private static final String PRODUCT_ID = "items.productId";
    // The quantity of the item that the query matched
    private static final String QUANTITY = "items.$.quantity";
    private static final String UPDATED_AT = "updatedAt";
    private static final int ATTEMPTS = 3;

    private final MongoTemplate mongoTemplate;

    public CartRepository(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    public Cart find(String userId) {
        Cart cart = mongoTemplate.findById(userId, Cart.class);
        return cart == null ? Cart.empty(userId) : cart;
    }

    // Adds to the quantity in the cart, creating the item and the cart when needed.
    // False if the cart would then hold more than max of this product.
    public boolean add(String userId, String productId, int quantity, int max) {
        if (quantity > max) {
            return false;
        }
        Query itemWithRoom = new Query(cartOf(userId).and(ITEMS).elemMatch(
                Criteria.where("productId").is(productId).and("quantity").lte(max - quantity)));
        Update increase = new Update().inc(QUANTITY, quantity).set(UPDATED_AT, Instant.now());
        Query cartWithoutProduct = new Query(cartOf(userId).and(PRODUCT_ID).ne(productId));
        Update push = new Update().push(ITEMS, new CartItem(productId, quantity)).set(UPDATED_AT, Instant.now());

        for (int attempt = 0; attempt < ATTEMPTS; attempt++) {
            if (mongoTemplate.updateFirst(itemWithRoom, increase, Cart.class).getMatchedCount() > 0) {
                return true;
            }
            try {
                mongoTemplate.upsert(cartWithoutProduct, push, Cart.class);
                return true;
            } catch (DuplicateKeyException exception) {
                // The cart exists and holds the product: either it has no room, or another request has just created
                // the cart or added the product. Trying again tells which.
            }
        }
        return false;
    }

    // False if the product isn't in the cart
    public boolean changeQuantity(String userId, String productId, int quantity) {
        Query cartWithProduct = new Query(cartOf(userId).and(PRODUCT_ID).is(productId));
        Update update = new Update().set(QUANTITY, quantity).set(UPDATED_AT, Instant.now());
        return mongoTemplate.updateFirst(cartWithProduct, update, Cart.class).getMatchedCount() > 0;
    }

    public void remove(String userId, String productId) {
        Update pull = new Update().pull(ITEMS, Query.query(Criteria.where("productId").is(productId)))
                .set(UPDATED_AT, Instant.now());
        mongoTemplate.updateFirst(new Query(cartOf(userId).and(PRODUCT_ID).is(productId)), pull, Cart.class);
    }

    private static Criteria cartOf(String userId) {
        return Criteria.where("_id").is(userId);
    }
}
