package com.lab_processing.lps.client;

import java.util.List;

/**
 * Request body sent to billing-service POST /billing/generate/{orderId}.
 * Mirrors billing-service's GenerateInvoiceRequest fields.
 *
 * patientId: billing requires @NotNull patientId — we use sampleId as proxy
 * since lps does not own patient data (known gap).
 *
 * patientUsername: used by billing to send notification via Notification_service.
 * lps does not know the patient's username either — left null for now.
 * When order-service integration is tightened, orderId → patientUsername lookup
 * can be added. Billing handles null gracefully (skips notification with a warning).
 *
 * testIds: list of test IDs so billing can fetch prices from inventory.
 */
public class BillingInvoiceRequest {

    private Long patientId;
    private String patientUsername;  // null for now — billing skips notification gracefully
    private List<Long> testIds;

    public BillingInvoiceRequest(Long patientId, String patientUsername, List<Long> testIds) {
        this.patientId = patientId;
        this.patientUsername = patientUsername;
        this.testIds = testIds;
    }

    public Long getPatientId() { return patientId; }
    public void setPatientId(Long patientId) { this.patientId = patientId; }

    public String getPatientUsername() { return patientUsername; }
    public void setPatientUsername(String patientUsername) { this.patientUsername = patientUsername; }

    public List<Long> getTestIds() { return testIds; }
    public void setTestIds(List<Long> testIds) { this.testIds = testIds; }
}