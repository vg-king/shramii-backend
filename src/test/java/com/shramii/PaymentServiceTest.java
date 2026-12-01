package com.shramii;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.shramii.common.BadRequestException;
import com.shramii.common.SignatureUtil;
import com.shramii.order.DeliveryOrder;
import com.shramii.order.OrderRepository;
import com.shramii.order.OrderStatus;
import com.shramii.payment.Payment;
import com.shramii.payment.PaymentDtos.VerifyPaymentRequest;
import com.shramii.payment.PaymentGateway;
import com.shramii.payment.PaymentRepository;
import com.shramii.payment.PaymentService;
import com.shramii.payment.PaymentStatus;
import com.shramii.payment.RazorpayProperties;
import com.shramii.security.UserPrincipal;
import com.shramii.user.Role;
import java.math.BigDecimal;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {
    private static final String SECRET = "key_secret";
    private static final String WEBHOOK_SECRET = "wh_secret";

    @Mock PaymentRepository payments;
    @Mock OrderRepository orders;
    @Mock PaymentGateway gateway;

    PaymentService service;
    DeliveryOrder order;
    Payment payment;
    final UserPrincipal customer = new UserPrincipal(1L, "user1@test.com", Role.CUSTOMER);

    @BeforeEach
    void setUp() {
        service = new PaymentService(payments, orders, gateway,
                new RazorpayProperties("", SECRET, WEBHOOK_SECRET), new ObjectMapper());
        order = TestData.order(10L, TestData.user(1L, Role.CUSTOMER), OrderStatus.CREATED);
        payment = new Payment();
        payment.setOrder(order);
        payment.setRazorpayOrderId("order_abc");
        payment.setAmount(new BigDecimal("250.00"));
    }

    private VerifyPaymentRequest request(String signature) {
        return new VerifyPaymentRequest("order_abc", "pay_123", signature);
    }

    @Test
    void validSignatureMarksOrderPaid() {
        when(payments.findByRazorpayOrderId("order_abc")).thenReturn(Optional.of(payment));
        String sig = SignatureUtil.hmacSha256Hex(SECRET, "order_abc|pay_123");

        service.verify(customer, request(sig));

        assertEquals(OrderStatus.PAID, order.getStatus());
        assertEquals(PaymentStatus.CAPTURED, payment.getStatus());
    }

    @Test
    void forgedSignatureIsRejectedAndOrderStaysCreated() {
        when(payments.findByRazorpayOrderId("order_abc")).thenReturn(Optional.of(payment));

        assertThrows(BadRequestException.class, () -> service.verify(customer, request("fake")));

        assertEquals(OrderStatus.CREATED, order.getStatus());
    }

    @Test
    void sameWebhookTwiceIsProcessedOnlyOnce() {
        when(payments.findByRazorpayOrderId("order_abc")).thenReturn(Optional.of(payment));
        String body = "{\"event\":\"payment.captured\",\"payload\":{\"payment\":{\"entity\":"
                + "{\"id\":\"pay_123\",\"order_id\":\"order_abc\"}}}}";
        String sig = SignatureUtil.hmacSha256Hex(WEBHOOK_SECRET, body);

        service.handleWebhook(body, sig);
        service.handleWebhook(body, sig); // would throw "Cannot move order from PAID to PAID" if not idempotent

        assertEquals(OrderStatus.PAID, order.getStatus());
        assertEquals(PaymentStatus.CAPTURED, payment.getStatus());
    }

    @Test
    void webhookWithBadSignatureIsRejected() {
        assertThrows(BadRequestException.class, () -> service.handleWebhook("{}", "bad"));
        verifyNoInteractions(payments);
    }
}
