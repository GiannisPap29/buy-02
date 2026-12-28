package com.ecommerce.productservice.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.IndexInfo;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.ResultMatcher;
import org.testcontainers.containers.MongoDBContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import com.ecommerce.productservice.model.Category;
import com.ecommerce.productservice.model.Product;
import com.ecommerce.productservice.repository.ProductRepository;

// GET /api/products with filters, sort and pages (ADR-024), against a real MongoDB. No Kafka: searching doesn't use it.
@SpringBootTest(properties = {
        "security.jwt.secret=" + TestTokens.SECRET, "eureka.client.enabled=false",
        "spring.kafka.listener.auto-startup=false"
})
@AutoConfigureMockMvc
@Testcontainers
class ProductSearchIntegrationTest {

    @Container
    static final MongoDBContainer MONGO = new MongoDBContainer("mongo:8.2");

    @DynamicPropertySource
    static void containerProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.data.mongodb.uri", () -> MONGO.getReplicaSetUrl("products_db"));
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ProductRepository repository;

    @Autowired
    private MongoTemplate mongoTemplate;

    @BeforeEach
    void products() {
        repository.deleteAll();
        save("Desk lamp", "Warm light", 25.0, Category.HOME, "s1");
        save("Novel (2nd edition)", "A story about a LAMPLIGHTER", 10.0, Category.BOOKS, "s1");
        save("Laptop", null, 900.0, Category.ELECTRONICS, "s2");
        save("Λάμπα γραφείου", "Φωτιστικό", 25.0, Category.HOME, "s2");
        save("Old thing", "Saved before categories existed", 5.0, null, "s2");
    }

    @Test
    void withoutFiltersReturnsTheNewestFirst() throws Exception {
        search("")
                .andExpect(jsonPath("$.total").value(5))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(12))
                .andExpect(jsonPath("$.items[*].name",
                        contains("Old thing", "Λάμπα γραφείου", "Laptop", "Novel (2nd edition)", "Desk lamp")));
    }

    @Test
    void keywordMatchesPartsOfWordsInNameAndDescription() throws Exception {
        search("q=lam").andExpect(names("Desk lamp", "Novel (2nd edition)"));
        search("q=LAMP desk").andExpect(names("Desk lamp"));
        search("q=λάμπ").andExpect(names("Λάμπα γραφείου"));
        search("q= ").andExpect(jsonPath("$.total").value(5));
    }

    @Test
    void keywordIsTextNotARegularExpression() throws Exception {
        search("q=(2nd").andExpect(names("Novel (2nd edition)"));
        search("q=.*").andExpect(jsonPath("$.total").value(0));
    }

    @Test
    void filtersCanBeCombined() throws Exception {
        search("category=HOME").andExpect(names("Desk lamp", "Λάμπα γραφείου"));
        search("minPrice=10&maxPrice=25").andExpect(names("Desk lamp", "Λάμπα γραφείου", "Novel (2nd edition)"));
        search("category=HOME&userId=s1&minPrice=20&q=light").andExpect(names("Desk lamp"));
        search("category=TOYS").andExpect(jsonPath("$.total").value(0));
    }

    @Test
    void productsWithoutACategoryAreFoundUnderOther() throws Exception {
        search("category=OTHER").andExpect(names("Old thing"));
    }

    @Test
    void sortsByPriceInBothDirections() throws Exception {
        search("sort=priceAsc").andExpect(jsonPath("$.items[*].price", contains(5.0, 10.0, 25.0, 25.0, 900.0)));
        search("sort=priceDesc").andExpect(jsonPath("$.items[*].price", contains(900.0, 25.0, 25.0, 10.0, 5.0)));
    }

    @Test
    void pagesDontOverlapAndTheTotalCountsEveryMatch() throws Exception {
        search("sort=priceAsc&size=3").andExpect(jsonPath("$.total").value(5))
                .andExpect(jsonPath("$.items[*].name", contains("Old thing", "Novel (2nd edition)", "Desk lamp")));
        search("sort=priceAsc&size=3&page=1").andExpect(jsonPath("$.total").value(5))
                .andExpect(jsonPath("$.items[*].name", contains("Λάμπα γραφείου", "Laptop")));
        search("page=9").andExpect(jsonPath("$.items").isEmpty()).andExpect(jsonPath("$.total").value(5));
    }

    @ParameterizedTest
    @CsvSource({
            "category=CARS, category", "minPrice=-1, minPrice", "maxPrice=cheap, maxPrice",
            "minPrice=5&maxPrice=1, priceRange", "sort=name, sort", "page=-1, page", "size=0, size", "size=101, size"
    })
    void invalidParametersReturn400NamingTheField(String query, String field) throws Exception {
        String body = mockMvc.perform(get("/api/products?" + query))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.details." + field).isNotEmpty())
                .andReturn().getResponse().getContentAsString();

        assertThat(body).doesNotContain("java.", "com.ecommerce");
    }

    @Test
    void searchIndexesExist() {
        assertThat(mongoTemplate.indexOps(Product.class).getIndexInfo()).extracting(IndexInfo::getName)
                .contains("price_id", "category_price_id", "userId");
    }

    private ResultActions search(String query) throws Exception {
        return mockMvc.perform(get("/api/products?" + query)).andExpect(status().isOk());
    }

    private static ResultMatcher names(String... names) {
        return jsonPath("$.items[*].name", containsInAnyOrder(names));
    }

    private void save(String name, String description, Double price, Category category, String userId) {
        Product product = new Product();
        product.setName(name);
        product.setDescription(description);
        product.setPrice(price);
        product.setQuantity(1);
        product.setCategory(category);
        product.setUserId(userId);
        repository.save(product);
    }
}
