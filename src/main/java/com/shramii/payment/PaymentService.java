package com.shramii.payment;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.shramii.common.BadRequestException;
import com.shramii.common.ConflictException;
import com.shramii.common.NotFoundException;
import com.shramii.common.SignatureUtil;
import com.shramii.order.DeliveryOrder;
import com.shramii.order.OrderRepository;
import com.shramii.order.OrderStatus;
import com.shramii.payment.PaymentDtos.CreatePaymentResponse;
import com.shramii.payment.PaymentDtos.VerifyPaymentRequest;
import com.shramii.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PaymentService {
    private final PaymentRepository payments;
    private final OrderRepository orders;
    private final PaymentGateway gateway;
    private final RazorpayProperties props;
    private final ObjectMapper mapper;

    @Transactional
    public CreatePaymentResponse createOrder(UserPrincipal user, Long orderId) {
        DeliveryOrder order = orders.findById(orderId)
                .orElseThrow(() -> new NotFoundException("Order " + orderId + " not found"));
        if (!order.getCustomer().getId().equals(user.id())) {
            throw new AccessDeniedException("Not your order");
        }
        if (order.getStatus() != OrderStatus.CREATED) {
            throw new ConflictException("Order is already " + order.getStatus());
        }
        Payment p = payments.findByOrderIdAndStatus(orderId, PaymentStatus.CREATED)
                .orElseGet(() -> newPayment(order));
        return new CreatePaymentResponse(p.getRazorpayOrderId(),
                p.getAmount().movePointRight(2).longValueExact(), "INR", props.keyId());
    }

    /** Called by the client after checkout. We trust only the HMAC signature, never the browser's word. */
    @Transactional
    public void verify(UserPrincipal user, VerifyPaymentRequest req) {
        Payment p = payments.findByRazorpayOrderId(req.razorpayOrderId())
                .orElseThrow(() -> new NotFoundException("Payment order not found"));
        if (!p.getOrder().getCustomer().getId().equals(user.id())) {
            throw new AccessDeniedException("Not your order");
        }
        String expected = SignatureUtil.hmacSha256Hex(props.keySecret(),
                req.razorpayOrderId() + "|" + req.razorpayPaymentId());
        if (!SignatureUtil.matches(expected, req.razorpaySignature())) {
            throw new BadRequestException("Invalid payment signature");
        }
        markCaptured(p, req.razorpayPaymentId());
    }

    /** Server-to-server webhook. Signature is over the RAW body with the webhook secret. */
    @Transactional
    public void handleWebhook(String rawBody, String signature) {
        String expected = SignatureUtil.hmacSha256Hex(props.webhookSecret(), rawBody);
        if (!SignatureUtil.matches(expected, signature)) {
            throw new BadRequestException("Invalid webhook signature");
        }
        JsonNode root;
        try {
            root = mapper.readTree(rawBody);
        } catch (JsonProcessingException e) {
            throw new BadRequestException("Malformed webhook body");
        }
        if (!"payment.captured".equals(root.path("event").asText())) {
            return; // other events are acknowledged and ignored
        }
        JsonNode entity = root.path("payload").path("payment").path("entity");
        payments.findByRazorpayOrderId(entity.path("order_id").asText())
                .ifPresent(p -> markCaptured(p, entity.path("id").asText()));
    }

    private Payment newPayment(DeliveryOrder order) {
        Payment p = new Payment();
        p.setOrder(order);
        p.setRazorpayOrderId(gateway.createOrder(order.getAmount(), "order_" + order.getId()));
        p.setAmount(order.getAmount());
        return payments.save(p);
    }


    private void markCaptured(Payment p, String razorpayPaymentId) {
        if (p.getStatus() == PaymentStatus.CAPTURED) {
            return;
        }
        p.setRazorpayPaymentId(razorpayPaymentId);
        p.setStatus(PaymentStatus.CAPTURED);
        p.getOrder().moveTo(OrderStatus.PAID);
    }
}
