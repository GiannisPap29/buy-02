package com.ecommerce.orderservice.client;

import com.ecommerce.orderservice.exception.ServiceUnavailableException;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.Optional;

// Reads products from product-service (found through Eureka). GET /api/products/{id} is public: no token needed.
@Component
public class ProductClient {

    private final RestClient restClient;

    public ProductClient(RestClient.Builder productRestClientBuilder) {
        this.restClient = productRestClientBuilder.baseUrl("http://product-service").build();
    }

    // Empty if the product doesn't exist (any more)
    public Optional<Product> find(String productId) {
        try {
            return Optional.ofNullable(restClient.get().uri("/api/products/{id}", productId)
                    .retrieve().body(Product.class));
        } catch (HttpClientErrorException.NotFound exception) {
            return Optional.empty();
        } catch (RestClientException | IllegalStateException exception) {
            // IllegalStateException: no product-service instance registered in Eureka
            throw new ServiceUnavailableException("Product service unavailable", exception);
        }
    }
}
