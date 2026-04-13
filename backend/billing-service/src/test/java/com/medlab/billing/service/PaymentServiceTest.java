package com.medlab.billing.service;

import com.medlab.billing.client.UserClient;
import com.medlab.billing.dto.NotificationRequest;
import com.medlab.billing.dto.PaymentRequest;
import com.medlab.billing.dto.PaymentResponse;
import com.medlab.billing.exception.InvalidPaymentStateException;
import com.medlab.billing.model.*;
import com.medlab.billing.repository.PaymentRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {

    @Mock private PaymentRepository paymentRepository;
    @Mock private BillingService billingService;
    @Mock private UserClient userClient;
    @Mock private TransactionIdGenerator txnIdGen;

    @InjectMocks
    private PaymentService paymentService;

    private Invoice pendingInvoice(Long id, Long patientId) {
        return Invoice.builder()
                .id(id).patientId(patientId)
                .invoiceNumber("INV-2026-000" + id)
                .amount(new BigDecimal("45.00"))
                .status(InvoiceStatus.PENDING)
                .dueDate(LocalDate.now())
                .createdAt(LocalDateTime.now()).build();
    }

    private PaymentRequest buildRequest(Long invoiceId, PaymentMethod method, String amount) {
        PaymentRequest req = new PaymentRequest();
        req.setInvoiceId(invoiceId);
        req.setPaymentMethod(method);
        req.setAmount(new BigDecimal(amount));
        return req;
    }

    @Test
    @DisplayName("processPayment: always records PAID status (mocked gateway)")
    void processPayment_alwaysReturnsPaid() {
        PaymentRequest req = buildRequest(1L, PaymentMethod.UPI, "45.00");
        when(billingService.findInvoiceOrThrow(1L)).thenReturn(pendingInvoice(1L, 10L));
        when(billingService.markPaid(1L)).thenReturn(pendingInvoice(1L, 10L));
        when(txnIdGen.next()).thenReturn("TXN-20260401-0001");
        when(paymentRepository.save(any(Payment.class))).thenAnswer(i -> i.getArgument(0));

        PaymentResponse response = paymentService.processPayment(req);

        assertThat(response.getPaymentStatus()).isEqualTo(PaymentStatus.PAID);
        assertThat(response.getTransactionId()).isEqualTo("TXN-20260401-0001");
        assertThat(response.getAmount()).isEqualByComparingTo("45.00");
        assertThat(response.getPaymentMethod()).isEqualTo(PaymentMethod.UPI);
        assertThat(response.getInvoiceId()).isEqualTo(1L);
        assertThat(response.getMessage()).contains("TXN-20260401-0001");
        assertThat(response.getPaidAt()).isNotNull();
    }

    @Test
    @DisplayName("processPayment: persists payment record with correct fields")
    void processPayment_savesPaymentRecord() {
        PaymentRequest req = buildRequest(1L, PaymentMethod.CREDIT_CARD, "45.00");
        when(billingService.findInvoiceOrThrow(1L)).thenReturn(pendingInvoice(1L, 10L));
        when(billingService.markPaid(1L)).thenReturn(pendingInvoice(1L, 10L));
        when(txnIdGen.next()).thenReturn("TXN-20260401-0001");
        when(paymentRepository.save(any(Payment.class))).thenAnswer(i -> i.getArgument(0));

        paymentService.processPayment(req);

        verify(paymentRepository).save(argThat(p ->
                p.getInvoiceId().equals(1L) &&
                        p.getPaymentMethod() == PaymentMethod.CREDIT_CARD &&
                        p.getStatus() == PaymentStatus.PAID &&
                        p.getTransactionId().equals("TXN-20260401-0001") &&
                        p.getAmountPaid().compareTo(new BigDecimal("45.00")) == 0
        ));
    }

    @Test
    @DisplayName("processPayment: sends PAYMENT_SUCCESS notification to patient")
    void processPayment_sendsPaymentSuccessNotification() {
        PaymentRequest req = buildRequest(1L, PaymentMethod.DEBIT_CARD, "45.00");
        when(billingService.findInvoiceOrThrow(1L)).thenReturn(pendingInvoice(1L, 10L));
        when(billingService.markPaid(1L)).thenReturn(pendingInvoice(1L, 10L));
        when(txnIdGen.next()).thenReturn("TXN-20260401-0001");
        when(paymentRepository.save(any(Payment.class))).thenAnswer(i -> i.getArgument(0));

        paymentService.processPayment(req);

        verify(userClient).createNotification(argThat(n ->
                n.getUserId().equals(10L) &&
                        n.getType().equals("PAYMENT_SUCCESS") &&
                        n.getMessage().contains("TXN-20260401-0001")
        ));
    }

    @Test
    @DisplayName("processPayment: notification failure does NOT prevent payment from succeeding")
    void processPayment_notificationFailure_doesNotBlock() {
        PaymentRequest req = buildRequest(2L, PaymentMethod.UPI, "30.00");
        when(billingService.findInvoiceOrThrow(2L)).thenReturn(pendingInvoice(2L, 20L));
        when(billingService.markPaid(2L)).thenReturn(pendingInvoice(2L, 20L));
        when(txnIdGen.next()).thenReturn("TXN-20260401-0002");
        when(paymentRepository.save(any(Payment.class))).thenAnswer(i -> i.getArgument(0));
        doThrow(new RuntimeException("User Service unavailable"))
                .when(userClient).createNotification(any(NotificationRequest.class));

        assertThatCode(() -> paymentService.processPayment(req))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("processPayment: propagates InvalidPaymentStateException when invoice is already PAID")
    void processPayment_alreadyPaidInvoice_throws() {
        PaymentRequest req = buildRequest(1L, PaymentMethod.UPI, "45.00");
        when(billingService.findInvoiceOrThrow(1L)).thenReturn(pendingInvoice(1L, 10L));
        when(billingService.markPaid(1L))
                .thenThrow(new InvalidPaymentStateException("Invoice INV-2026-0001 is already PAID."));

        assertThatThrownBy(() -> paymentService.processPayment(req))
                .isInstanceOf(InvalidPaymentStateException.class)
                .hasMessageContaining("already PAID");

        verify(paymentRepository, never()).save(any());
        verify(userClient, never()).createNotification(any());
    }

    @Test
    @DisplayName("processPayment: supports all three payment methods — UPI, CREDIT_CARD, DEBIT_CARD")
    void processPayment_allPaymentMethods() {
        for (PaymentMethod method : PaymentMethod.values()) {
            PaymentRequest req = buildRequest(1L, method, "45.00");
            when(billingService.findInvoiceOrThrow(1L)).thenReturn(pendingInvoice(1L, 10L));
            when(billingService.markPaid(1L)).thenReturn(pendingInvoice(1L, 10L));
            when(txnIdGen.next()).thenReturn("TXN-00000");
            when(paymentRepository.save(any(Payment.class))).thenAnswer(i -> i.getArgument(0));

            PaymentResponse res = paymentService.processPayment(req);
            assertThat(res.getPaymentMethod()).isEqualTo(method);
            assertThat(res.getPaymentStatus()).isEqualTo(PaymentStatus.PAID);

            reset(billingService, paymentRepository, txnIdGen, userClient);
        }
    }

    @Test
    @DisplayName("getPaymentsByInvoice: returns list of payment responses for a valid invoice")
    void getPaymentsByInvoice_returnsList() {
        when(billingService.findInvoiceOrThrow(1L)).thenReturn(pendingInvoice(1L, 10L));
        Payment p = Payment.builder()
                .id(1L).invoiceId(1L).amountPaid(new BigDecimal("45.00"))
                .paymentMethod(PaymentMethod.UPI).transactionId("TXN-20260401-0001")
                .status(PaymentStatus.PAID).paidAt(LocalDateTime.now()).build();
        when(paymentRepository.findByInvoiceId(1L)).thenReturn(List.of(p));

        List<PaymentResponse> responses = paymentService.getPaymentsByInvoice(1L);

        assertThat(responses).hasSize(1);
        assertThat(responses.get(0).getTransactionId()).isEqualTo("TXN-20260401-0001");
        assertThat(responses.get(0).getPaymentStatus()).isEqualTo(PaymentStatus.PAID);
        assertThat(responses.get(0).getPaymentMethod()).isEqualTo(PaymentMethod.UPI);
    }

    @Test
    @DisplayName("getPaymentsByInvoice: returns empty list when no payments made yet")
    void getPaymentsByInvoice_empty() {
        when(billingService.findInvoiceOrThrow(1L)).thenReturn(pendingInvoice(1L, 10L));
        when(paymentRepository.findByInvoiceId(1L)).thenReturn(List.of());

        assertThat(paymentService.getPaymentsByInvoice(1L)).isEmpty();
    }
}