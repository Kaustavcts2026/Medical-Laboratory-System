package com.medlab.order_service.dto;

import java.util.List;
import com.medlab.order_service.enums.OrderPriority;


public class CreateOrderRequest {

    private Long patientId;
    private Long requestedBy;
    private List<Long> tests;
    private OrderPriority priority;

    public Long getPatientId() {
        return patientId;
    }

    public void setPatientId(Long patientId) {
        this.patientId = patientId;
    }

    public Long getRequestedBy() {
        return requestedBy;
    }

    public void setRequestedBy(Long requestedBy) {
        this.requestedBy = requestedBy;
    }

    public List<Long> getTests() {
        return tests;
    }

    public void setTests(List<Long> tests) {
        this.tests = tests;
    }

    public OrderPriority getPriority() {
        return priority;
    }

    public void setPriority(OrderPriority priority) {
        this.priority = priority;
    }

}
