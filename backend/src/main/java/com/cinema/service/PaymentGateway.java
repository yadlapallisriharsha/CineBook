package com.cinema.service;

import java.math.BigDecimal;

/**
 * Abstraction over the payment provider. The app ships with MockPaymentGateway (no real money).
 * To go live, write RazorpayGateway / StripeGateway implementing this interface and mark it @Primary
 * (see docs/PAYMENTS.md).
 */
public interface PaymentGateway {
    /** @return the provider's transaction id; throws ApiException (402) if the payment is declined. */
    String charge(BigDecimal amount, String method, String reference);

    void refund(String providerRef, BigDecimal amount);
}
