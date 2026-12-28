package com.ecommerce.orderservice.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.IntStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.containers.MongoDBContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import com.ecommerce.orderservice.client.Product;
import com.ecommerce.orderservice.client.ProductClient;
import com.ecommerce.orderservice.exception.ServiceUnavailableException;

// The whole service (security, validation, MongoDB) against a real MongoDB; product-service is a mock ProductClient.
@SpringBootTest(properties = {"eureka.client.enabled=false", "security.jwt.secret=" + TestTokens.SECRET})
@AutoConfigureMockMvc
@Testcontainers
class CartApiIntegrationTest {

    @Container
    static final MongoDBContainer MONGO = new MongoDBContainer("mongo:8.2");

    @DynamicPropertySource
    static void containerProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.data.mongodb.uri", () -> MONGO.getReplicaSetUrl("orders_db"));
    }

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ProductClient products;

    private final String client = UUID.randomUUID().toString();

    @BeforeEach
    void products() {
        when(products.find(anyString())).thenReturn(Optional.empty());
        stock("lamp", 19.99, 5);
        stock("chair", 0.1, 100);
    }

    @Test
    void aNewClientHasAnEmptyCart() throws Exception {
        call(get("/api/cart")).andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isEmpty())
                .andExpect(jsonPath("$.total").value(0.0));
    }

    @Test
    void addingShowsTheProductAsItIsNowWithExactTotals() throws Exception {
        add("lamp", 2).andExpect(status().isOk());
        add("chair", 3).andExpect(jsonPath("$.items[*].productId", contains("lamp", "chair")))
                .andExpect(jsonPath("$.items[0].name").value("lamp name"))
                .andExpect(jsonPath("$.items[0].imageUrl").value("/img/lamp"))
                .andExpect(jsonPath("$.items[0].stock").value(5))
                .andExpect(jsonPath("$.items[0].subtotal").value(39.98))
                .andExpect(jsonPath("$.items[1].subtotal").value(0.3))
                .andExpect(jsonPath("$.total").value(40.28));

        stock("lamp", 10.0, 1);

        call(get("/api/cart")).andExpect(jsonPath("$.items[0].price").value(10.0))
                .andExpect(jsonPath("$.items[0].stock").value(1))
                .andExpect(jsonPath("$.items[0].quantity").value(2))
                .andExpect(jsonPath("$.total").value(20.3));
    }

    @Test
    void addingTheSameProductAgainRaisesItsQuantityUpToTheStock() throws Exception {
        add("lamp", 2);
        add("lamp", 3).andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].quantity").value(5));
        add("lamp", 1).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLICT"))
                .andExpect(jsonPath("$.message").value("Only 5 in stock"));
    }

    // Quick clicks or two tabs: nothing gets lost, and the stock limit still holds
    @Test
    void addingAtTheSameTimeCountsEveryRequest() throws Exception {
        List<Integer> statuses = IntStream.range(0, 8).parallel().mapToObj(i -> {
            try {
                return add("lamp", 1).andReturn().getResponse().getStatus();
            } catch (Exception exception) {
                throw new IllegalStateException(exception);
            }
        }).toList();

        assertThat(statuses).containsOnly(200, 409);
        assertThat(statuses.stream().filter(status -> status == 200)).hasSize(5);
        call(get("/api/cart")).andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].quantity").value(5));
    }

    @Test
    void quantityCanBeChangedWithinTheStock() throws Exception {
        add("lamp", 1);
        change("lamp", 4).andExpect(status().isOk()).andExpect(jsonPath("$.items[0].quantity").value(4));
        change("lamp", 6).andExpect(status().isConflict());
        change("chair", 1).andExpect(status().isNotFound());
        call(get("/api/cart")).andExpect(jsonPath("$.items[0].quantity").value(4));
    }

    @Test
    void removingTwiceIsFine() throws Exception {
        add("lamp", 1);
        add("chair", 1);
        call(delete("/api/cart/items/lamp")).andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].productId", contains("chair")));
        call(delete("/api/cart/items/lamp")).andExpect(status().isOk());
    }

    @Test
    void aDeletedProductStaysVisibleButCostsNothing() throws Exception {
        add("lamp", 1);
        add("chair", 1);
        when(products.find("lamp")).thenReturn(Optional.empty());

        call(get("/api/cart")).andExpect(jsonPath("$.items[0].productId").value("lamp"))
                .andExpect(jsonPath("$.items[0].name").isEmpty())
                .andExpect(jsonPath("$.items[0].stock").value(0))
                .andExpect(jsonPath("$.total").value(0.1));
    }

    @Test
    void unknownAndSoldOutProductsCantBeAdded() throws Exception {
        add("nothing", 1).andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("NOT_FOUND"));
        stock("lamp", 1.0, 0);
        add("lamp", 1).andExpect(status().isConflict()).andExpect(jsonPath("$.message").value("Out of stock"));
    }

    @Test
    void aCartHoldsAtMost50Products() throws Exception {
        for (int i = 0; i < 50; i++) {
            stock("p" + i, 1.0, 9);
            add("p" + i, 1).andExpect(status().isOk());
        }
        add("lamp", 1).andExpect(status().isConflict());
        add("p1", 1).andExpect(status().isOk());
    }

    @Test
    void everyClientHasTheirOwnCart() throws Exception {
        add("lamp", 1);

        mockMvc.perform(get("/api/cart").header("Authorization", bearer("someone-else", "CLIENT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isEmpty());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "{}|productId", "{\"productId\":\"lamp\"}|quantity", "{\"productId\":\"lamp\",\"quantity\":0}|quantity",
            "{\"productId\":\"../me\",\"quantity\":1}|productId"
    })
    void invalidItemsReturn400(String body, String field) throws Exception {
        call(post("/api/cart/items").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details." + field).isNotEmpty());
    }

    @Test
    void otherErrorsAreJsonToo() throws Exception {
        call(post("/api/cart/items").contentType(MediaType.APPLICATION_JSON).content("{"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("Malformed request body"));
        call(post("/api/cart/items").contentType(MediaType.TEXT_PLAIN).content("lamp"))
                .andExpect(status().isBadRequest());
        call(patch("/api/cart")).andExpect(status().isMethodNotAllowed());
        call(get("/api/cart/unknown")).andExpect(status().isNotFound());
    }

    @Test
    void onlyClientsHaveACart() throws Exception {
        mockMvc.perform(get("/api/cart")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
        mockMvc.perform(get("/api/cart").header("Authorization", "Bearer " + TestTokens.expiredToken("c", "CLIENT")))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/cart").header("Authorization", bearer("s1", "SELLER")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Only clients have a cart"));
        mockMvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }

    @Test
    void productServiceDownIs503AndUnexpectedErrorsHideTheirCause() throws Exception {
        when(products.find("lamp")).thenThrow(new ServiceUnavailableException("Product service unavailable", null));
        add("lamp", 1).andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("SERVICE_UNAVAILABLE"));

        when(products.find("chair")).thenThrow(new IllegalArgumentException("secret"));
        add("chair", 1).andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.message").value("Internal server error"));
    }

    private void stock(String id, double price, int quantity) {
        when(products.find(id)).thenReturn(
                Optional.of(new Product(id, id + " name", price, quantity, List.of("/img/" + id))));
    }

    private ResultActions add(String productId, int quantity) throws Exception {
        return call(post("/api/cart/items").contentType(MediaType.APPLICATION_JSON)
                .content("{\"productId\":\"%s\",\"quantity\":%d}".formatted(productId, quantity)));
    }

    private ResultActions change(String productId, int quantity) throws Exception {
        return call(put("/api/cart/items/" + productId).contentType(MediaType.APPLICATION_JSON)
                .content("{\"quantity\":%d}".formatted(quantity)));
    }

    private ResultActions call(MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request.header("Authorization", bearer(client, "CLIENT")));
    }

    private static String bearer(String userId, String role) {
        return "Bearer " + TestTokens.token(userId, role);
    }
}
