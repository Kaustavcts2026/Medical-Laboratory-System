package com.lab_processing.lps.service.impl;

import com.lab_processing.lps.client.BillingClient;
import com.lab_processing.lps.client.BillingInvoiceRequest;
import com.lab_processing.lps.dto.request.EnterResultRequest;
import com.lab_processing.lps.entity.ProcessingJob;
import com.lab_processing.lps.entity.QCRecord;
import com.lab_processing.lps.entity.Result;
import com.lab_processing.lps.entity.enums.ProcessingJobStatus;
import com.lab_processing.lps.entity.enums.QCStatus;
import com.lab_processing.lps.entity.enums.ResultStatus;
import com.lab_processing.lps.exception.InvalidJobStateException;
import com.lab_processing.lps.repository.ProcessingJobRepository;
import com.lab_processing.lps.repository.QCRecordRepository;
import com.lab_processing.lps.repository.ResultRepository;
import com.lab_processing.lps.service.ProcessingJobService;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class ProcessingJobServiceImpl implements ProcessingJobService {

    private final ProcessingJobRepository repository;
    private final ResultRepository resultRepository;
    private final QCRecordRepository qcRecordRepository;
    private final BillingClient billingClient;

    public ProcessingJobServiceImpl(
            ProcessingJobRepository repository,
            ResultRepository resultRepository,
            QCRecordRepository qcRecordRepository,
            BillingClient billingClient
    ) {
        this.repository = repository;
        this.resultRepository = resultRepository;
        this.qcRecordRepository = qcRecordRepository;
        this.billingClient = billingClient;
    }

    @Override
    public ProcessingJob createJob(Long sampleId, Long testId) {
        ProcessingJob job = new ProcessingJob();
        job.setSampleId(sampleId);
        job.setTestId(testId);
        job.setStatus(ProcessingJobStatus.CREATED);
        job.setCreatedAt(LocalDateTime.now());
        return repository.save(job);
    }

    @Override
    public ProcessingJob startProcessing(Long jobId) {
        ProcessingJob job = getJob(jobId);
        if (job.getStatus() != ProcessingJobStatus.CREATED &&
                job.getStatus() != ProcessingJobStatus.SAMPLE_RECEIVED) {
            throw new InvalidJobStateException(
                    "Job cannot be started in status: " + job.getStatus());
        }
        job.setStatus(ProcessingJobStatus.IN_PROCESS);
        job.setStartedAt(LocalDateTime.now());
        job.setUpdatedAt(LocalDateTime.now());
        return repository.save(job);
    }

    @Override
    public ProcessingJob markQCPending(Long jobId) {
        ProcessingJob job = getJob(jobId);
        if (job.getStatus() != ProcessingJobStatus.IN_PROCESS) {
            throw new InvalidJobStateException("QC can be marked only after processing");
        }
        job.setStatus(ProcessingJobStatus.QC_PENDING);
        job.setUpdatedAt(LocalDateTime.now());
        return repository.save(job);
    }

    @Override
    public ProcessingJob completeJob(Long jobId) {
        ProcessingJob job = getJob(jobId);
        if (job.getStatus() != ProcessingJobStatus.QC_PENDING) {
            throw new InvalidJobStateException("Job cannot be completed before QC");
        }
        job.setStatus(ProcessingJobStatus.COMPLETED);
        job.setCompletedAt(LocalDateTime.now());
        job.setUpdatedAt(LocalDateTime.now());
        return repository.save(job);
    }

    @Override
    public ProcessingJob cancelJob(Long jobId) {
        ProcessingJob job = getJob(jobId);
        if (job.getStatus() == ProcessingJobStatus.COMPLETED) {
            throw new InvalidJobStateException("Completed job cannot be cancelled");
        }
        job.setStatus(ProcessingJobStatus.CANCELLED);
        job.setUpdatedAt(LocalDateTime.now());
        return repository.save(job);
    }

    @Override
    public void enterResult(Long sampleId, EnterResultRequest request) {
        ProcessingJob job = repository.findBySampleId(sampleId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Processing job not found"));

        Result result = new Result();
        result.setProcessingJob(job);
        result.setResult(request.getResult());
        result.setEnteredBy(request.getEnteredBy());
        result.setEnteredAt(LocalDateTime.now());
        result.setStatus(ResultStatus.ENTERED);
        result.setCreatedAt(LocalDateTime.now());
        resultRepository.save(result);

        job.setStatus(ProcessingJobStatus.ENTERED);
        job.setUpdatedAt(LocalDateTime.now());
        repository.save(job);

        // QC CHECK — original logic preserved exactly
        double value = extractValueFromResultJson(request.getResult());
        if (value > 10.0) {
            QCRecord qcRecord = new QCRecord();
            qcRecord.setProcessingJob(job);
            qcRecord.setRemarks("Abnormal result value detected: " + value);
            qcRecord.setQcStatus("FAILED");
            qcRecord.setStatus(QCStatus.FAILED);
            qcRecord.setCreatedAt(LocalDateTime.now());
            qcRecordRepository.save(qcRecord);
            System.out.println(
                    "EVENT: QCAlert → Job " + job.getId() + " flagged (value=" + value + ")"
            );
        }
    }

    @Override
    public void approveResult(Long sampleId) {
        ProcessingJob job = repository.findBySampleId(sampleId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Processing job not found"));

        Result result = resultRepository.findByProcessingJob(job)
                .orElseThrow(() ->
                        new IllegalArgumentException("Result not found for job"));

        if (result.getStatus() != ResultStatus.ENTERED) {
            throw new InvalidJobStateException("Only ENTERED results can be approved");
        }

        // Approve result
        result.setStatus(ResultStatus.APPROVED);
        result.setUpdatedAt(LocalDateTime.now());
        resultRepository.save(result);

        // Complete job
        job.setStatus(ProcessingJobStatus.COMPLETED);
        job.setCompletedAt(LocalDateTime.now());
        job.setUpdatedAt(LocalDateTime.now());
        repository.save(job);

        // INTEGRATION: call Billing Service with testId so billing can fetch price from inventory.
        // sampleId used as patientId proxy — lps does not own patient data (known gap).
        // BillingClientFallback ensures result approval never blocks if billing is down.
        try {
            BillingInvoiceRequest billingRequest = new BillingInvoiceRequest(
                    job.getSampleId(),             // patientId proxy
                    null,                          // patientUsername unknown to lps — billing skips notification gracefully
                    List.of(job.getTestId())       // testIds for price lookup
            );
            billingClient.generateInvoice(job.getSampleId(), billingRequest);
            System.out.println(
                    "Billing triggered for sampleId/orderId=" + job.getSampleId()
            );
        } catch (Exception e) {
            System.err.println(
                    "Billing call failed for sampleId=" + job.getSampleId()
                            + ": " + e.getMessage()
            );
        }
    }

    private ProcessingJob getJob(Long jobId) {
        return repository.findById(jobId)
                .orElseThrow(() ->
                        new IllegalArgumentException("ProcessingJob not found: " + jobId)
                );
    }

    private double extractValueFromResultJson(String resultJson) {
        try {
            String valuePart = resultJson.split("value\":")[1];
            String number = valuePart.split(",")[0];
            return Double.parseDouble(number.trim());
        } catch (Exception e) {
            return 0.0;
        }
    }
}