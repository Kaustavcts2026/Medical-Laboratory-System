package com.medlab.billing.controller;

import com.medlab.billing.dto.GenerateInvoiceRequest;
import com.medlab.billing.dto.InvoiceResponse;
import com.medlab.billing.service.BillingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
@Tag(name = "Billing", description = "Invoice generation and retrieval")
public class BillingController {

    private final BillingService billingService;

    @PostMapping("/billing/generate/{orderId}")
    // FIX: hasAnyRole() prepends ROLE_ automatically — inconsistent with our JwtFilter
    // which stores plain role strings. Switched to hasAnyAuthority() throughout.
    @PreAuthorize("hasAnyAuthority('LAB_TECH', 'ADMIN')")
    @Operation(
            summary = "Generate invoice for an approved order",
            description = "Triggered by Lab Processing Service when a result is approved. " +
                    "Fetches test prices from Inventory Service and notifies patient."
    )
    public ResponseEntity<InvoiceResponse> generateInvoice(
            @PathVariable Long orderId,
            @Valid @RequestBody GenerateInvoiceRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(billingService.generateInvoice(orderId, request));
    }

    @GetMapping("/invoices/{id}")
    @PreAuthorize("hasAnyAuthority('ADMIN', 'PHYSICIAN', 'LAB_TECH', 'RECEPTIONIST', 'PATIENT')")
    @Operation(summary = "Get invoice by ID")
    public ResponseEntity<InvoiceResponse> getInvoiceById(@PathVariable Long id) {
        return ResponseEntity.ok(billingService.getInvoiceById(id));
    }

    @GetMapping("/invoices/order/{orderId}")
    @PreAuthorize("hasAnyAuthority('ADMIN', 'PHYSICIAN', 'LAB_TECH', 'RECEPTIONIST', 'PATIENT')")
    @Operation(summary = "Get invoice by order ID")
    public ResponseEntity<InvoiceResponse> getInvoiceByOrderId(@PathVariable Long orderId) {
        return ResponseEntity.ok(billingService.getInvoiceByOrderId(orderId));
    }

    @GetMapping("/invoices/patient/{patientId}")
    @PreAuthorize("hasAnyAuthority('ADMIN', 'PHYSICIAN', 'RECEPTIONIST', 'PATIENT')")
    @Operation(summary = "Get all invoices for a patient")
    public ResponseEntity<List<InvoiceResponse>> getInvoicesByPatient(
            @PathVariable Long patientId) {
        return ResponseEntity.ok(billingService.getInvoicesByPatient(patientId));
    }
}