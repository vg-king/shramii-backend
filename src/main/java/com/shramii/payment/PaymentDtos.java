package com.shramii.payment;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public final class PaymentDtos {
    private PaymentDtos() {
    }

    public record CreatePaymentRequest(@NotNull Long orderId) {
    }

    public record CreatePaymentResponse(String razorpayOrderId, long amountInPaise, String currency, String keyId) {
    }

    public record VerifyPaymentRequest(@NotBlank String razorpayOrderId, @NotBlank String razorpayPaymentId,
                                       @NotBlank String razorpaySignature) {
    }
}
