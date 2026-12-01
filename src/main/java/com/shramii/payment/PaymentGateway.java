package com.shramii.payment;

import java.math.BigDecimal;

public interface PaymentGateway {

    String createOrder(BigDecimal amountInr, String receipt);
}
