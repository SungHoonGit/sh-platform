package com.shplatform.companyinsight.domain.nps;

import com.shplatform.companyinsight.domain.sync.SyncProgressListener;
import com.shplatform.companyinsight.infrastructure.address.CompanyAddressEntity;
import com.shplatform.companyinsight.infrastructure.address.CompanyAddressRepository;
import com.shplatform.companyinsight.infrastructure.company.CompanyEntity;
import com.shplatform.companyinsight.infrastructure.company.CompanyRepository;
import com.shplatform.companyinsight.infrastructure.nps.NpsApiClient;
import com.shplatform.companyinsight.infrastructure.nps.NpsBulkWriter;
import com.shplatform.companyinsight.infrastructure.nps.NpsWorkplaceMonthlyEntity;
import com.shplatform.companyinsight.infrastructure.nps.NpsWorkplaceMonthlyRepository;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CharsetDecoder;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NpsImportServiceImpl implements NpsImportService {
    private static final Logger log = LoggerFactory.getLogger(NpsImportServiceImpl.class);
    private static final Charset MS949 = Charset.forName("MS949");
    private static final int API_MAX_ROWS = 10000;
    private static final int API_PER_PAGE = 1000;
    private static final int HISTORY_MAX_MONTHS = 36;
    private static final int HISTORY_MAX_COMPANIES = 200;

    private final NpsWorkplaceMonthlyRepository npsRepository;
    private final CompanyRepository companyRepository;
    private final CompanyAddressRepository addressRepository;
    private final NpsApiClient apiClient;
    private final NpsBulkWriter bulkWriter;

    public NpsImportServiceImpl(NpsWorkplaceMonthlyRepository npsRepository,
                                CompanyRepository companyRepository,
                                CompanyAddressRepository addressRepository,
                                NpsApiClient apiClient,
                                NpsBulkWriter bulkWriter) {
        this.npsRepository = npsRepository;
        this.companyRepository = companyRepository;
        this.addressRepository = addressRepository;
        this.apiClient = apiClient;
        this.bulkWriter = bulkWriter;
    }

    @Override
    @Transactional
    public ImportResult importCsv(String filePath, String referenceYyyymm) {
        Path path = Path.of(filePath);
        Charset charset = detectCharset(path);
        int total = 0;
        int inserted = 0;
        int skipped = 0;
        int failed = 0;
        try (BufferedReader br = Files.newBufferedReader(path, charset)) {
            String headerLine = br.readLine();
            if (headerLine == null) {
                return new ImportResult(0, 0, 0, 0);
            }
            Map<String, Integer> idx = headerIndex(headerLine);
            String ref = (referenceYyyymm != null && !referenceYyyymm.isBlank()) ? referenceYyyymm : "000000";
            String line;
            while ((line = br.readLine()) != null) {
                if (line.isBlank()) continue;
                total++;
                try {
                    String[] cols = line.split(",", -1);
                    String bizNo = digits(get(cols, idx, "사업자등록번호", "사업장등록번호", "bizno"));
                    String name = text(get(cols, idx, "사업장명", "사업장명칭", "업체명", "name"));
                    if (name.isBlank()) { skipped++; continue; }
                    Integer count = toInt(get(cols, idx, "가입자수", "직원수", "employee"));
                    boolean saved = saveRow(bizNo, name,
                            text(get(cols, idx, "사업장주소", "주소", "address")),
                            digits(get(cols, idx, "우편번호", "zip")),
                            count, count,
                            toLong(get(cols, idx, "당월고지금액", "고지금액", "charge")),
                            toInt(get(cols, idx, "신규취득자수", "신규")),
                            toInt(get(cols, idx, "상실가입자수", "상실")),
                            ref, path.getFileName().toString());
                    if (saved) inserted++; else skipped++;
                } catch (Exception ex) {
                    failed++;
                    if (failed <= 5) log.warn("NPS row skip: {}", ex.toString());
                }
            }
        } catch (IOException e) {
            throw new IllegalArgumentException("Cannot read CSV: " + filePath, e);
        }
        log.info("NPS import done file={} ref={} total={} inserted={} skipped={} failed={}",
                path.getFileName(), referenceYyyymm, total, inserted, skipped, failed);
        return new ImportResult(total, inserted, skipped, failed);
    }

    @Override
    public ImportResult importApi(int maxRows) {
        int target = Math.max(1, Math.min(maxRows, API_MAX_ROWS));
        String uddi = apiClient.resolveUddi();
        int perPage = Math.min(API_PER_PAGE, target);
        int page = 1;
        int total = 0;
        int inserted = 0;
        int skipped = 0;
        int failed = 0;
        while (total < target) {
            NpsApiClient.PageResult result = apiClient.fetchPage(uddi, page, perPage);
            if (result.rows().isEmpty()) break;
            for (NpsApiClient.NpsRow row : result.rows()) {
                if (total >= target) break;
                total++;
                try {
                    String name = text(row.workplaceName());
                    if (name.isBlank()) { skipped++; continue; }
                    String ref = row.referenceYyyymm() != null && row.referenceYyyymm().length() == 6
                            ? row.referenceYyyymm() : "000000";
                    boolean saved = saveRow(row.bizNo(), name, text(row.addressText()), row.postalCode(),
                            row.subscriberCount(), row.subscriberCount(), row.monthlyCharge(),
                            row.newJoinCount(), row.lostJoinCount(), ref, row.sourceFileName());
                    if (saved) inserted++; else skipped++;
                } catch (Exception ex) {
                    failed++;
                    if (failed <= 5) log.warn("NPS API row skip: {}", ex.toString());
                }
            }
            if ((long) page * perPage >= result.totalCount()) break;
            page++;
        }
        log.info("NPS API import done uddi={} total={} inserted={} skipped={} failed={}",
                uddi, total, inserted, skipped, failed);
        return new ImportResult(total, inserted, skipped, failed);
    }

    @Override
    public ImportResult importHistory(int months, int companyLimit) {
        int targetMonths = Math.max(1, Math.min(months, HISTORY_MAX_MONTHS));
        int targetCompanies = Math.max(1, Math.min(companyLimit, HISTORY_MAX_COMPANIES));
        List<NpsApiClient.UddiMonth> monthsList = apiClient.resolveUddiHistory(targetMonths);
        List<Object[]> candidates = npsRepository.findHistoryCandidates(targetMonths, targetCompanies);
        int total = 0;
        int inserted = 0;
        int skipped = 0;
        int failed = 0;
        for (Object[] candidate : candidates) {
            Long companyId = ((Number) candidate[0]).longValue();
            String bizNo = (String) candidate[1];
            if (bizNo == null || bizNo.isBlank()) continue;
            for (NpsApiClient.UddiMonth month : monthsList) {
                try {
                    List<NpsApiClient.NpsRow> rows = apiClient.fetchByBizNo(month.uddi(), bizNo);
                    for (NpsApiClient.NpsRow row : rows) {
                        total++;
                        try {
                            String name = text(row.workplaceName());
                            if (name.isBlank()) { skipped++; continue; }
                            String ref = month.referenceYyyymm() != null ? month.referenceYyyymm() : row.referenceYyyymm();
                            if (ref == null || ref.length() != 6) ref = "000000";
                            boolean saved = saveRow(row.bizNo() != null ? row.bizNo() : bizNo, name,
                                    text(row.addressText()), row.postalCode(),
                                    row.subscriberCount(), row.subscriberCount(), row.monthlyCharge(),
                                    row.newJoinCount(), row.lostJoinCount(), ref, row.sourceFileName(), companyId);
                            if (saved) inserted++; else skipped++;
                        } catch (Exception ex) {
                            failed++;
                            if (failed <= 5) log.warn("NPS history row skip: {}", ex.toString());
                        }
                    }
                } catch (Exception ex) {
                    failed++;
                    if (failed <= 5) {
                        log.warn("NPS history request failed company={} uddi={}: {}",
                                companyId, month.uddi(), ex.toString());
                    }
                }
            }
        }
        log.info("NPS history import done months={} companies={} total={} inserted={} skipped={} failed={}",
                monthsList.size(), candidates.size(), total, inserted, skipped, failed);
        return new ImportResult(total, inserted, skipped, failed);
    }

    @Override
    public ImportResult importSnapshot(int maxRows) {
        return importSnapshot(maxRows, null);
    }

    @Override
    public ImportResult importSnapshot(int maxRows, SyncProgressListener listener) {
        int target = maxRows > 0 ? maxRows : Integer.MAX_VALUE;
        int perPage = maxRows > 0 ? Math.min(API_PER_PAGE, Math.max(1, maxRows)) : API_PER_PAGE;
        String uddi = apiClient.resolveUddi();
        int page = 1;
        int total = 0;
        int inserted = 0;
        int skipped = 0;
        int failed = 0;
        int companiesCreated = 0;
        int addressesCreated = 0;
        long effectiveTotal = 0;
        while (total < target) {
            NpsApiClient.PageResult result = fetchPageWithRetry(uddi, page, perPage);
            if (result.rows().isEmpty()) break;
            if (result.totalCount() > 0) {
                effectiveTotal = result.totalCount();
                if (target != Integer.MAX_VALUE) {
                    effectiveTotal = Math.min(effectiveTotal, target);
                }
            }
            List<NpsApiClient.NpsRow> rows = result.rows();
            int remaining = target - total;
            if (rows.size() > remaining) rows = rows.subList(0, remaining);
            total += rows.size();
            try {
                NpsBulkWriter.WriteResult written = bulkWriter.writePage(rows);
                inserted += written.inserted();
                skipped += written.skipped();
                failed += written.failed();
                companiesCreated += written.companiesCreated();
                addressesCreated += written.addressesCreated();
            } catch (RuntimeException ex) {
                failed += rows.size();
                log.warn("NPS snapshot page failed page={}: {}", page, ex.toString());
            }
            String detail = "page=" + page + ", inserted=" + inserted
                    + ", skipped=" + skipped + ", failed=" + failed;
            notifyProgress(listener, total, effectiveTotal, detail);
            if (page == 1 || page % 10 == 0) {
                log.info("NPS snapshot progress page={} processed={}/{} inserted={} skipped={} failed={}",
                        page, total, effectiveTotal, inserted, skipped, failed);
            }
            if (result.totalCount() > 0 && (long) page * perPage >= result.totalCount()) break;
            if (rows.size() < perPage) break;
            page++;
        }
        log.info("NPS snapshot import done uddi={} pages={} total={} inserted={} skipped={} failed={} "
                        + "companiesCreated={} addressesCreated={}",
                uddi, page, total, inserted, skipped, failed, companiesCreated, addressesCreated);
        return new ImportResult(total, inserted, skipped, failed);
    }

    private void notifyProgress(SyncProgressListener listener, long processed, long total, String detail) {
        if (listener == null) return;
        try {
            listener.update(processed, total, detail);
        } catch (RuntimeException ex) {
            log.debug("NPS progress listener failed: {}", ex.toString());
        }
    }

    private NpsApiClient.PageResult fetchPageWithRetry(String uddi, int page, int perPage) {
        RuntimeException last = null;
        for (int attempt = 0; attempt < 3; attempt++) {
            try {
                return apiClient.fetchPage(uddi, page, perPage);
            } catch (RuntimeException ex) {
                last = ex;
                if (attempt < 2) {
                    try {
                        Thread.sleep(500L * (attempt + 1));
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        throw ex;
                    }
                }
            }
        }
        throw last;
    }

    private boolean saveRow(String bizNo, String name, String addressText, String postalCode,
                            Integer employeeCount, Integer subscriberCount, Long monthlyCharge,
                            Integer newJoinCount, Integer lostJoinCount, String ref, String sourceName) {
        return saveRow(bizNo, name, addressText, postalCode, employeeCount, subscriberCount, monthlyCharge,
                newJoinCount, lostJoinCount, ref, sourceName, null);
    }

    private boolean saveRow(String bizNo, String name, String addressText, String postalCode,
                            Integer employeeCount, Integer subscriberCount, Long monthlyCharge,
                            Integer newJoinCount, Integer lostJoinCount, String ref, String sourceName,
                            Long forcedCompanyId) {
        String norm = normalize(name);
        if (bizNo != null && npsRepository.existsByBizNoAndReferenceYyyymmAndWorkplaceNameNorm(bizNo, ref, norm)) {
            return false;
        }
        NpsWorkplaceMonthlyEntity e = new NpsWorkplaceMonthlyEntity();
        e.setBizNo(bizNo);
        e.setWorkplaceName(name);
        e.setWorkplaceNameNorm(norm);
        e.setAddressText(addressText);
        e.setPostalCode(postalCode);
        e.setEmployeeCount(employeeCount);
        e.setSubscriberCount(subscriberCount);
        e.setMonthlyCharge(monthlyCharge);
        e.setNewJoinCount(newJoinCount);
        e.setLostJoinCount(lostJoinCount);
        e.setReferenceYyyymm(ref);
        e.setSourceFileName(sourceName);
        Long companyId = forcedCompanyId != null ? forcedCompanyId : resolveCompanyId(bizNo, name);
        e.setCompanyId(companyId);
        npsRepository.save(e);
        upsertWorkplaceAddress(companyId, addressText, postalCode);
        return true;
    }

    private void upsertWorkplaceAddress(Long companyId, String addressText, String postalCode) {
        if (companyId == null || addressText == null || addressText.isBlank()) return;
        String text = addressText.length() > 500 ? addressText.substring(0, 500) : addressText;
        if (addressRepository.existsByCompanyIdAndAddressTypeAndAddressText(companyId, "WORKPLACE", text)) return;
        CompanyAddressEntity a = new CompanyAddressEntity();
        a.setCompanyId(companyId);
        a.setAddressType("WORKPLACE");
        a.setAddressText(text);
        a.setPostalCode(postalCode);
        a.setGeocodeStatus("PENDING");
        a.setSourceCode("NPS");
        a.setIsPrimary(!addressRepository.existsByCompanyId(companyId));
        addressRepository.save(a);
    }

    private Long resolveCompanyId(String bizNo, String name) {
        if (bizNo == null || bizNo.isBlank()) return null;
        Optional<CompanyEntity> existing = companyRepository.findFirstByBizNo(bizNo);
        if (existing.isPresent()) return existing.get().getId();
        return npsRepository.findFirstByBizNoOrderByIdAsc(bizNo)
                .map(NpsWorkplaceMonthlyEntity::getCompanyId)
                .filter(Objects::nonNull)
                .orElseGet(() -> createCompany(bizNo, name));
    }

    private Long createCompany(String bizNo, String name) {
        CompanyEntity c = new CompanyEntity();
        c.setCompanyKey("biz-" + bizNo);
        c.setDisplayName(name);
        c.setBizNo(bizNo);
        c.setSourceUpdatedAt(LocalDateTime.now());
        return companyRepository.save(c).getId();
    }

    private Charset detectCharset(Path path) {
        byte[] sample = new byte[8192];
        int n;
        try (InputStream in = Files.newInputStream(path)) {
            n = in.read(sample);
        } catch (IOException e) {
            return StandardCharsets.UTF_8;
        }
        if (n <= 0) return StandardCharsets.UTF_8;
        if (n >= 3 && (sample[0] & 0xFF) == 0xEF && (sample[1] & 0xFF) == 0xBB && (sample[2] & 0xFF) == 0xBF) {
            return StandardCharsets.UTF_8;
        }
        int len = n;
        for (int i = n - 1; i >= 0; i--) {
            if (sample[i] == '\n') { len = i + 1; break; }
        }
        CharsetDecoder decoder = StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT);
        try {
            decoder.decode(ByteBuffer.wrap(sample, 0, len));
            return StandardCharsets.UTF_8;
        } catch (CharacterCodingException e) {
            return MS949;
        }
    }

    private Map<String, Integer> headerIndex(String headerLine) {
        String clean = headerLine.replace("\uFEFF", "");
        String[] cols = clean.split(",", -1);
        Map<String, Integer> map = new HashMap<>();
        for (int i = 0; i < cols.length; i++) map.put(text(cols[i]), i);
        return map;
    }

    private String get(String[] cols, Map<String, Integer> idx, String... names) {
        for (String n : names) {
            Integer i = idx.get(n);
            if (i != null && i >= 0 && i < cols.length) return cols[i];
        }
        return null;
    }

    private String text(String v) {
        return v == null ? "" : v.trim().replace("\"", "");
    }

    private String digits(String v) {
        if (v == null) return null;
        String d = v.replaceAll("[^0-9]", "");
        return d.isEmpty() ? null : d;
    }

    private Integer toInt(String v) {
        try {
            String d = digits(v);
            return d == null ? null : Integer.parseInt(d);
        } catch (Exception e) {
            return null;
        }
    }

    private Long toLong(String v) {
        try {
            String d = digits(v);
            return d == null ? null : Long.parseLong(d);
        } catch (Exception e) {
            return null;
        }
    }

    private String normalize(String s) {
        return s == null ? "" : s.toLowerCase(Locale.ROOT)
                .replaceAll("\\s+", "")
                .replaceAll("[()\\[\\]{}\\-_/.,]", "");
    }
}
