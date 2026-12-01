package com.shramii.payment;

import com.shramii.common.GatewayException;
import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;


@Component
public class RazorpayGateway implements PaymentGateway {
    private final RazorpayProperties props;
    private final RestClient client;

    public RazorpayGateway(RazorpayProperties props) {
        this.props = props;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5_000);
        factory.setReadTimeout(10_000);
        this.client = RestClient.builder()
                .baseUrl("https://api.razorpay.com/v1")
                .requestFactory(factory)
                .build();
    }

    @Override
    @SuppressWarnings("unchecked")
    public String createOrder(BigDecimal amountInr, String receipt) {
        if (props.keyId() == null || props.keyId().isBlank()) {
            return "order_mock_" + UUID.randomUUID().toString().replace("-", "").substring(0, 14);
        }
        try {
            Map<String, Object> body = Map.of(
                    "amount", amountInr.movePointRight(2).longValueExact(),
                    "currency", "INR",
                    "receipt", receipt);
            Map<String, Object> resp = client.post().uri("/orders")
                    .headers(h -> h.setBasicAuth(props.keyId(), props.keySecret()))
                    .body(body)
                    .retrieve()
                    .body(Map.class);
            return (String) resp.get("id");
        } catch (RestClientException | NullPointerException | ArithmeticException e) {
            throw new GatewayException("Could not create payment order");
        }
    }
}
