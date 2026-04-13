package com.lab_processing.lps.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Feign client to call Billing Service (P5 — Port 8085).
 * Called by ProcessingJobServiceImpl.approveResult() on result approval.
 *
 * Sends a BillingInvoiceRequest body containing patientId and testIds
 * so billing can look up test prices from inventory and calculate the total.
 *
 * Fallback: BillingClientFallback — logs silently, result approval never blocks.
 */
@FeignClient(name = "billing-service", fallback = BillingClientFallback.class)
public interface BillingClient {

    @PostMapping("/billing/generate/{orderId}")
    void generateInvoice(
            @PathVariable("orderId") Long orderId,
            @RequestBody BillingInvoiceRequest request
    );
}