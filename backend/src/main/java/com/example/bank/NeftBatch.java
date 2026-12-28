package com.example.bank;

import java.util.concurrent.TimeUnit;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class NeftBatch {
    private final NeftService service;

    public NeftBatch(NeftService service) { this.service = service; }

    @Scheduled(fixedDelayString = "${neft.batch-minutes:2}", timeUnit = TimeUnit.MINUTES)
    public void run() {
        for (String reference : service.pending()) {
            try {
                service.settle(reference);
            } catch (Exception e) {
                LoggerFactory.getLogger(getClass()).error("NEFT {} failed to settle", reference, e);
            }
        }
    }
}