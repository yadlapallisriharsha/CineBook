package com.cinema.service;

import com.cinema.exception.ApiException;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.UUID;

/** Fake gateway for development and demos: always succeeds, except method "FAIL" which simulates a decline. */
@Component
public class MockPaymentGateway implements PaymentGateway {

    @Override
    public String charge(BigDecimal amount, String method, String reference) {
        if ("FAIL".equals(method)) throw ApiException.paymentFailed("Payment declined (simulated)");
        return "MOCK-" + UUID.randomUUID().toString().substring(0, 12).toUpperCase();
    }

    @Override
    public void refund(String providerRef, BigDecimal amount) {
        // nothing to do for the mock
    }
}
