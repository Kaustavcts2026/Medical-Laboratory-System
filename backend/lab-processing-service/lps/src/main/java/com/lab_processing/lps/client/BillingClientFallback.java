package com.lab_processing.lps.client;

import org.springframework.stereotype.Component;

/**
 * Fallback for BillingClient.
 * If billing-service is unreachable, result approval still completes successfully.
 * A warning is logged so the operator knows billing was not triggered.
 */
@Component
public class BillingClientFallback implements BillingClient {

    @Override
    public void generateInvoice(Long orderId, BillingInvoiceRequest request) {
        System.err.println(
                "FALLBACK: BillingClient unavailable — invoice NOT generated for orderId=" + orderId
        );
    }
}