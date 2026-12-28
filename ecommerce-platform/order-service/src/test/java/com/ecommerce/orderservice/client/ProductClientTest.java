package com.ecommerce.orderservice.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withResourceNotFound;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import com.ecommerce.orderservice.exception.ServiceUnavailableException;

class ProductClientTest {

    private MockRestServiceServer server;
    private ProductClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = new ProductClient(builder);
    }

    @Test
    void readsTheProductAndIgnoresOtherFields() {
        server.expect(requestTo("http://product-service/api/products/p1")).andRespond(withSuccess("""
                {"id":"p1","name":"Lamp","price":19.99,"quantity":3,"category":"HOME","userId":"s1",
                 "imageUrls":["/api/media/images/m1","/api/media/images/m2"]}""", MediaType.APPLICATION_JSON));

        Product product = client.find("p1").orElseThrow();

        assertThat(product.name()).isEqualTo("Lamp");
        assertThat(product.quantity()).isEqualTo(3);
        assertThat(product.coverImage()).isEqualTo("/api/media/images/m1");
    }

    @Test
    void missingProductIsEmpty() {
        server.expect(requestTo("http://product-service/api/products/gone")).andRespond(withResourceNotFound());

        assertThat(client.find("gone")).isEmpty();
    }

    @Test
    void brokenProductServiceIsReportedAsUnavailable() {
        server.expect(requestTo("http://product-service/api/products/p1")).andRespond(withServerError());

        assertThatThrownBy(() -> client.find("p1")).isInstanceOf(ServiceUnavailableException.class);
    }
}
