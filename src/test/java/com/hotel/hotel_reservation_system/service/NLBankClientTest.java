package com.hotel.hotel_reservation_system.service;

import com.hotel.hotel_reservation_system.config.NLBankProperties;
import com.hotel.hotel_reservation_system.exception.BadRequestException;
import com.hotel.hotel_reservation_system.exception.ConflictException;
import com.hotel.hotel_reservation_system.exception.ServiceUnavailableException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.net.ConnectException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import org.springframework.http.HttpStatus;

class NLBankClientTest {

    private static final String API_URL = "https://nl-bank.test";
    private static final String CREATE_URL = API_URL + "/api/v1/payment-intents";
    private static final String INTENT_ID = "01MB03NSWC4KTKS68Q760ZQAFB";

    private NLBankProperties properties;
    private MockRestServiceServer server;
    private NLBankClient client;

    @BeforeEach
    void setUp() {
        properties = new NLBankProperties();
        properties.setApiUrl(API_URL);
        properties.setMerchantId("merchant-1");
        properties.setApiKey("sb_test.key");
        properties.setCheckoutOrigin("https://checkout.test");
        RestClient.Builder builder = RestClient.builder()
                .baseUrl(API_URL)
                .defaultHeader("Authorization", "Bearer sb_test.key");
        server = MockRestServiceServer.bindTo(builder).build();
        client = new NLBankClient(properties, builder.build());
    }

    @Test
    void createIntentPostsOrderAndParsesCheckoutResponse() {
        server.expect(requestTo(CREATE_URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Idempotency-Key", "order-key-1"))
                .andExpect(content().json("""
                        {"amount_minor":10000,"currency":"USD","external_order_id":"order-key-1",
                         "description":"Reservation RS-1"}
                        """))
                .andRespond(withSuccess("""
                        {"id":"%s","merchant_id":"merchant-1","external_order_id":"order-key-1",
                         "amount_minor":10000,"currency":"USD","status":"requires_payment",
                         "checkout_url":"https://checkout.test/checkout/token123",
                         "expires_at":"2026-12-29T05:31:55Z","created_at":"2026-12-29T05:16:55Z"}
                        """.formatted(INTENT_ID), MediaType.APPLICATION_JSON));

        NLBankClient.NLBankIntent intent = client.createIntent(
                10000, "USD", "order-key-1", "Reservation RS-1", "order-key-1");

        assertThat(intent.id()).isEqualTo(INTENT_ID);
        assertThat(intent.merchantId()).isEqualTo("merchant-1");
        assertThat(intent.externalOrderId()).isEqualTo("order-key-1");
        assertThat(intent.amountMinor()).isEqualTo(10000L);
        assertThat(intent.currency()).isEqualTo("USD");
        assertThat(intent.status()).isEqualTo("requires_payment");
        assertThat(intent.checkoutUrl()).isEqualTo("https://checkout.test/checkout/token123");
        server.verify();
    }

    @Test
    void getIntentParsesStatusResponse() {
        server.expect(requestTo(CREATE_URL + "/" + INTENT_ID))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                        {"id":"%s","merchant_id":"merchant-1","external_order_id":"order-key-1",
                         "amount_minor":10000,"currency":"USD","status":"succeeded",
                         "refund_status":"unrefunded","refunded_minor":0,
                         "expires_at":"2026-12-29T05:31:55Z"}
                        """.formatted(INTENT_ID), MediaType.APPLICATION_JSON));

        NLBankClient.NLBankIntent intent = client.getIntent(INTENT_ID);

        assertThat(intent.id()).isEqualTo(INTENT_ID);
        assertThat(intent.status()).isEqualTo("succeeded");
        assertThat(intent.amountMinor()).isEqualTo(10000L);
        server.verify();
    }

    @Test
    void createIntentMapsInvalidKeyToBadRequest() {
        server.expect(requestTo(CREATE_URL))
                .andRespond(withStatus(HttpStatus.UNAUTHORIZED)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"error\":{\"code\":\"INVALID_API_KEY\",\"message\":\"Invalid or inactive sandbox API key.\"}}"));

        assertThatThrownBy(() -> client.createIntent(10000, "USD", "k", "d", "k"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("INVALID_API_KEY");
    }

    @Test
    void createIntentMapsOrderConflictToConflictException() {
        server.expect(requestTo(CREATE_URL))
                .andRespond(withStatus(HttpStatus.CONFLICT)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"error\":{\"code\":\"ORDER_ALREADY_EXISTS\",\"message\":\"duplicate\"}}"));

        assertThatThrownBy(() -> client.createIntent(10000, "USD", "k", "d", "k"))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("ORDER_ALREADY_EXISTS");
    }

    @Test
    void createIntentMapsValidationErrorToBadRequest() {
        server.expect(requestTo(CREATE_URL))
                .andRespond(withStatus(HttpStatus.UNPROCESSABLE_ENTITY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"error\":{\"code\":\"VALIDATION_ERROR\",\"message\":\"amount must be an integer\"}}"));

        assertThatThrownBy(() -> client.createIntent(10000, "USD", "k", "d", "k"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("VALIDATION_ERROR");
    }

    @Test
    void createIntentMapsCheckoutUnavailableToServiceUnavailable() {
        server.expect(requestTo(CREATE_URL))
                .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"error\":{\"code\":\"CHECKOUT_UNAVAILABLE\",\"message\":\"disabled\"}}"));

        assertThatThrownBy(() -> client.createIntent(10000, "USD", "k", "d", "k"))
                .isInstanceOf(ServiceUnavailableException.class)
                .hasMessageContaining("CHECKOUT_UNAVAILABLE");
    }

    @Test
    void networkFailureFailsClosedWithServiceUnavailable() {
        server.expect(requestTo(CREATE_URL))
                .andRespond(request -> {
                    throw new ConnectException("connection refused");
                });

        assertThatThrownBy(() -> client.createIntent(10000, "USD", "k", "d", "k"))
                .isInstanceOf(ServiceUnavailableException.class)
                .hasMessageContaining("unreachable");
    }
}
