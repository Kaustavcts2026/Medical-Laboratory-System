package com.medlab.billing.client;

import com.medlab.billing.dto.NotificationRequest;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Calls User Service (P1 — Port 8081).
 * Used by BillingService and PaymentService to push
 * in-app notifications to the patient after:
 *   - invoice generation  → type: INVOICE_GENERATED
 *   - payment success     → type: PAYMENT_SUCCESS
 *
 * Resolved via Eureka when the full system is running.
 * For standalone testing, override:
 *   spring.cloud.openfeign.client.config.user-service.url=http://localhost:8081
 */
@FeignClient(name = "user-service", fallback = UserClientFallback.class)
public interface UserClient {

    @PostMapping("/notifications")
    ResponseEntity<Void> createNotification(@RequestBody NotificationRequest request);
}