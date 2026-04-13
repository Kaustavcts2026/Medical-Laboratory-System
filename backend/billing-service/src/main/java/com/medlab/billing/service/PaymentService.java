package com.medlab.billing.service;

import com.medlab.billing.client.UserClient;
import com.medlab.billing.dto.NotificationRequest;
import com.medlab.billing.dto.PaymentRequest;
import com.medlab.billing.dto.PaymentResponse;
import com.medlab.billing.model.Invoice;
import com.medlab.billing.model.Payment;
import com.medlab.billing.model.PaymentStatus;
import com.medlab.billing.repository.PaymentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final BillingService billingService;
    private final UserClient userClient;
    private final TransactionIdGenerator txnIdGen;

    // ── Process (Mocked) Payment ─────────────────────────────

    @Transactional
    public PaymentResponse processPayment(PaymentRequest req) {

        // 1. Load invoice — throws 404 if not found
        Invoice invoice = billingService.findInvoiceOrThrow(req.getInvoiceId());

        // 2. State guard — throws InvalidPaymentStateException if PAID/CANCELLED
        billingService.markPaid(req.getInvoiceId());

        // 3. Generate mock transaction ID
        String txnId = txnIdGen.next();
        LocalDateTime now = LocalDateTime.now();

        // 4. Persist payment record (always PAID — no real gateway)
        Payment payment = Payment.builder()
                .invoiceId(req.getInvoiceId())
                .amountPaid(req.getAmount())
                .paymentMethod(req.getPaymentMethod())
                .transactionId(txnId)
                .status(PaymentStatus.PAID)
                .paidAt(now)
                .build();
        paymentRepository.save(payment);

        log.info("Payment recorded: txn={} | invoice={} | method={} | amount={}",
                txnId, req.getInvoiceId(), req.getPaymentMethod(), req.getAmount());

        // 5. Notify patient — failure must NOT block payment response
        notifyPaymentSuccess(invoice, payment);

        return PaymentResponse.builder()
                .transactionId(txnId)
                .invoiceId(req.getInvoiceId())
                .amount(req.getAmount())
                .paymentMethod(req.getPaymentMethod())
                .paymentStatus(PaymentStatus.PAID)
                .paidAt(now)
                .message("Payment successful. Transaction ID: " + txnId)
                .build();
    }

    // ── Payment History ──────────────────────────────────────

    @Transactional(readOnly = true)
    public List<PaymentResponse> getPaymentsByInvoice(Long invoiceId) {
        billingService.findInvoiceOrThrow(invoiceId); // 404 guard
        return paymentRepository.findByInvoiceId(invoiceId)
                .stream().map(this::toResponse).collect(Collectors.toList());
    }

    // ── Private helpers ──────────────────────────────────────

    private void notifyPaymentSuccess(Invoice invoice, Payment payment) {
        try {
            String msg = String.format(
                    "Payment of ₹%s via %s was successful. Transaction ID: %s.",
                    payment.getAmountPaid(), payment.getPaymentMethod(), payment.getTransactionId()
            );
            userClient.createNotification(
                    NotificationRequest.builder()
                            .userId(invoice.getPatientId())
                            .message(msg)
                            .type("PAYMENT_SUCCESS")
                            .build()
            );
        } catch (Exception ex) {
            log.error("Notification failed after payment txn={}: {}",
                    payment.getTransactionId(), ex.getMessage());
        }
    }

    private PaymentResponse toResponse(Payment p) {
        return PaymentResponse.builder()
                .transactionId(p.getTransactionId())
                .invoiceId(p.getInvoiceId())
                .amount(p.getAmountPaid())
                .paymentMethod(p.getPaymentMethod())
                .paymentStatus(p.getStatus())
                .paidAt(p.getPaidAt())
                .build();
    }
}