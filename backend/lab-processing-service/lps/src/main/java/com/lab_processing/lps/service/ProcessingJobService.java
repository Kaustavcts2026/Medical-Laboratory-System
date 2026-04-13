package com.lab_processing.lps.service;

import com.lab_processing.lps.dto.request.EnterResultRequest;
import com.lab_processing.lps.entity.ProcessingJob;

public interface ProcessingJobService {

    //create a new processing job
    ProcessingJob createJob(Long sampleId, Long testId);

    // start lab processing
    ProcessingJob startProcessing(Long jobId);

    // mark job ready for QC
    ProcessingJob markQCPending(Long jobId);

    // Complete the job after QC
    ProcessingJob completeJob(Long jobId);

    // cancel the job
    ProcessingJob cancelJob(Long jobId);

    void enterResult(Long sampleId, EnterResultRequest request);

    void approveResult(Long sampleId);
}