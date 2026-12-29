package com.shplatform.companyinsight.domain.region;

import com.shplatform.companyinsight.infrastructure.address.CompanyAddressEntity;
import com.shplatform.companyinsight.infrastructure.address.CompanyAddressRepository;
import com.shplatform.companyinsight.infrastructure.region.JusoAddressClient;
import com.shplatform.companyinsight.infrastructure.region.LegalDistrictEntity;
import com.shplatform.companyinsight.infrastructure.region.LegalDistrictRepository;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LegalCodeMappingServiceImpl implements LegalCodeMappingService {

    private static final Logger log = LoggerFactory.getLogger(LegalCodeMappingServiceImpl.class);
    private static final int PAGE_SIZE = 1000;
    private static final int JUSO_MAX_PER_RUN = 2000;
    private static final long JUSO_DELAY_MS = 30;

    private final CompanyAddressRepository addressRepository;
    private final LegalDistrictRepository districtRepository;
    private final JusoAddressClient jusoClient;

    public LegalCodeMappingServiceImpl(CompanyAddressRepository addressRepository,
                                       LegalDistrictRepository districtRepository,
                                       JusoAddressClient jusoClient) {
        this.addressRepository = addressRepository;
        this.districtRepository = districtRepository;
        this.jusoClient = jusoClient;
    }

    @Override
    @Transactional
    public MapResult mapPending(int limit, boolean useJuso) {
        int size = Math.max(1, Math.min(limit, 500_000));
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
