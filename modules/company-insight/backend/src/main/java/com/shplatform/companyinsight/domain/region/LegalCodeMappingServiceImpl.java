package com.shplatform.companyinsight.domain.region;

import com.shplatform.companyinsight.infrastructure.address.CompanyAddressEntity;
import com.shplatform.companyinsight.infrastructure.address.CompanyAddressRepository;
import com.shplatform.companyinsight.infrastructure.region.JusoAddressClient;
import com.shplatform.companyinsight.infrastructure.region.LegalDistrictEntity;
import com.shplatform.companyinsight.infrastructure.region.LegalDistrictRepository;
import jakarta.annotation.PreDestroy;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

@Service
public class LegalCodeMappingServiceImpl implements LegalCodeMappingService {

    private static final Logger log = LoggerFactory.getLogger(LegalCodeMappingServiceImpl.class);
    private static final int PAGE_SIZE = 1000;
    private static final int JUSO_MAX_PER_RUN = 100_000;
    private static final long JUSO_DELAY_MS = 30;

    private final CompanyAddressRepository addressRepository;
    private final LegalDistrictRepository districtRepository;
    private final JusoAddressClient jusoClient;
    private final RegionStatsService regionStatsService;
    private final AtomicBoolean running = new AtomicBoolean(false);
    private final ExecutorService executor = Executors.newSingleThreadExecutor(r -> {
        Thread thread = new Thread(r, "legal-code-mapping");
        thread.setDaemon(true);
        return thread;
    });
    private volatile MappingStatus state = new MappingStatus(false, null, null, null, null);

    public LegalCodeMappingServiceImpl(CompanyAddressRepository addressRepository,
                                       LegalDistrictRepository districtRepository,
                                       JusoAddressClient jusoClient,
                                       RegionStatsService regionStatsService) {
        this.addressRepository = addressRepository;
        this.districtRepository = districtRepository;
        this.jusoClient = jusoClient;
        this.regionStatsService = regionStatsService;
    }

    @Override
    public MappingStatus startMapping(boolean useJuso) {
        if (!running.compareAndSet(false, true)) {
            throw new IllegalStateException("법정동 매핑이 이미 실행 중입니다.");
        }
        MappingStatus initial = new MappingStatus(true, LocalDateTime.now().toString(), null, null, null);
        state = initial;
        try {
            executor.submit(() -> {
                try {
                    MapResult result = mapPending(Integer.MAX_VALUE, useJuso);
                    try {
                        regionStatsService.refresh();
                    } catch (RuntimeException ex) {
                        log.warn("region stats refresh failed after mapping: {}", ex.toString());
                    }
                    state = new MappingStatus(false, initial.startedAt(), LocalDateTime.now().toString(), result, null);
                } catch (RuntimeException ex) {
                    log.warn("legal code mapping failed: {}", ex.toString());
                    state = new MappingStatus(false, initial.startedAt(), LocalDateTime.now().toString(), null,
                            ex.getMessage());
                } finally {
                    running.set(false);
                }
            });
        } catch (RuntimeException ex) {
            running.set(false);
            state = new MappingStatus(false, initial.startedAt(), LocalDateTime.now().toString(), null, ex.getMessage());
            throw ex;
        }
        return initial;
    }

    @Override
    public MappingStatus status() {
        return state;
    }

    @PreDestroy
    void shutdown() {
        executor.shutdownNow();
    }

    // 페이지 단위 saveAll로 커밋되도록 전체 트랜잭션은 걸지 않는다 (중단 시에도 진행분 유지).
    @Override
    public MapResult mapPending(int limit, boolean useJuso) {
        int size = limit <= 0 ? Integer.MAX_VALUE : Math.min(limit, 1_000_000);
        List<LegalDistrictEntity> districts = districtRepository.findAll();
        LegalDistrictAddressParser parser = new LegalDistrictAddressParser(districts);

        int requested = 0;
        int localMatched = 0;
        Map<String, List<CompanyAddressEntity>> unmatchedByAddress = new LinkedHashMap<>();
        long lastId = 0;
        while (requested < size) {
            int pageSize = Math.min(PAGE_SIZE, size - requested);
            List<CompanyAddressEntity> rows = addressRepository.findUnmappedAfter(lastId, PageRequest.of(0, pageSize));
            if (rows.isEmpty()) {
                break;
            }
            for (CompanyAddressEntity row : rows) {
                requested++;
                lastId = row.getId() == null ? lastId : Math.max(lastId, row.getId());
                Optional<LegalDistrictAddressParser.Parsed> parsed = parser.parse(row.getAddressText());
                if (parsed.isPresent()) {
                    row.applyLegalCode(parsed.get().legalCode(), "LOCAL_PARSE");
                    localMatched++;
                } else {
                    unmatchedByAddress.computeIfAbsent(normalize(row.getAddressText()), k -> new ArrayList<>()).add(row);
                }
            }
            addressRepository.saveAll(rows);
            if (rows.size() < pageSize) {
                break;
            }
        }

        int jusoMatched = 0;
        if (useJuso && jusoClient.isConfigured() && !unmatchedByAddress.isEmpty()) {
            int calls = 0;
            List<CompanyAddressEntity> toSave = new ArrayList<>();
            for (Map.Entry<String, List<CompanyAddressEntity>> entry : unmatchedByAddress.entrySet()) {
                if (calls >= JUSO_MAX_PER_RUN) break;
                calls++;
                String keyword = entry.getValue().get(0).getAddressText();
                Optional<String> admCd = jusoClient.searchAdmCd(keyword);
                if (admCd.isPresent()) {
                    for (CompanyAddressEntity row : entry.getValue()) {
                        row.applyLegalCode(admCd.get(), "JUSO");
                        jusoMatched++;
                    }
                    toSave.addAll(entry.getValue());
                }
                sleepQuietly();
            }
            if (!toSave.isEmpty()) {
                addressRepository.saveAll(toSave);
            }
        }

        int unmatched = Math.max(0, requested - localMatched - jusoMatched);
        log.info("legal code mapping done requested={} local={} juso={} unmatched={}",
                requested, localMatched, jusoMatched, unmatched);
        return new MapResult(requested, localMatched, jusoMatched, unmatched);
    }

    private String normalize(String address) {
        return address == null ? "" : address.toLowerCase(Locale.ROOT).replaceAll("\\s+", "")
                .replaceAll("[()\\[\\]{}\\-_/.,]", "");
    }

    private void sleepQuietly() {
        try {
            Thread.sleep(JUSO_DELAY_MS);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
    }
}
