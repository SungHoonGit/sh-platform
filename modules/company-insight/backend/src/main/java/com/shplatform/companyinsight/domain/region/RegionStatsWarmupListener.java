package com.shplatform.companyinsight.domain.region;

import com.shplatform.companyinsight.infrastructure.region.RegionStatRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * 기동 후 region_stats가 비어 있으면 백그라운드에서 1회 채운다.
 */
@Component
public class RegionStatsWarmupListener {

    private static final Logger log = LoggerFactory.getLogger(RegionStatsWarmupListener.class);

    private final RegionStatRepository repository;
    private final RegionStatsService service;

    public RegionStatsWarmupListener(RegionStatRepository repository, RegionStatsService service) {
        this.repository = repository;
        this.service = service;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onReady() {
        if (repository.count() > 0) {
            return;
        }
        Thread thread = new Thread(() -> {
            try {
                int inserted = service.refresh();
                log.info("region stats warmed up rows={}", inserted);
            } catch (RuntimeException ex) {
                log.warn("region stats warmup failed: {}", ex.toString());
            }
        }, "region-stats-warmup");
        thread.setDaemon(true);
        thread.start();
    }
}
