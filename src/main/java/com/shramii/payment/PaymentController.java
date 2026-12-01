package com.shramii.payment;

import com.shramii.payment.PaymentDtos.CreatePaymentRequest;
import com.shramii.payment.PaymentDtos.CreatePaymentResponse;
import com.shramii.payment.PaymentDtos.VerifyPaymentRequest;
import com.shramii.security.UserPrincipal;
import jakarta.validation.Valid;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/payments")
@RequiredArgsConstructor
public class PaymentController {
    private final PaymentService paymentService;

    @PostMapping("/create-order")
    @PreAuthorize("hasRole('CUSTOMER')")
    public CreatePaymentResponse createOrder(@AuthenticationPrincipal UserPrincipal user,
                                             @Valid @RequestBody CreatePaymentRequest req) {
        return paymentService.createOrder(user, req.orderId());
    }

    @PostMapping("/verify")
    @PreAuthorize("hasRole('CUSTOMER')")
    public Map<String, String> verify(@AuthenticationPrincipal UserPrincipal user,
                                      @Valid @RequestBody VerifyPaymentRequest req) {
        paymentService.verify(user, req);
        return Map.of("status", "PAID");
    }


    @PostMapping("/webhook")
    public Map<String, String> webhook(@RequestBody String rawBody,
                                       @RequestHeader(value = "X-Razorpay-Signature", required = false) String signature) {
        paymentService.handleWebhook(rawBody, signature);
        return Map.of("status", "ok");
    }
}
