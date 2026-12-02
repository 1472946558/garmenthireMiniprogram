package com.garment.recruit.pin;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class PinRefreshScheduler {
    private final PinService service;
    public PinRefreshScheduler(PinService service) { this.service = service; }

    @Scheduled(fixedDelayString = "${app.pin-refresh-ms:600000}")
    public void refresh() { service.refreshDue(); }
}
