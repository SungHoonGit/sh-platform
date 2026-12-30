package com.shplatform.companyinsight.domain.registry;

import com.shplatform.companyinsight.domain.region.LegalDistrictAddressParser;
import com.shplatform.companyinsight.infrastructure.registry.BusinessEntity;
import com.shplatform.companyinsight.infrastructure.registry.BusinessRepository;
import com.shplatform.companyinsight.infrastructure.registry.EstablishmentEntity;
import com.shplatform.companyinsight.infrastructure.registry.EstablishmentRepository;
import com.shplatform.companyinsight.infrastructure.registry.EstablishmentSourceEntity;
import com.shplatform.companyinsight.infrastructure.registry.EstablishmentSourceRepository;
import com.shplatform.companyinsight.infrastructure.region.LegalDistrictRepository;
import jakarta.annotation.PreDestroy;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CharsetDecoder;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class RegistryImportServiceImpl implements RegistryImportService {

    private static final Logger log = LoggerFactory.getLogger(RegistryImportServiceImpl.class);
    private static final String SOURCE_KCOMWEL = "KCOMWEL_FILE";
    private static final String SOURCE_SBIZ = "SBIZ_FILE";
    private static final int CHUNK_SIZE = 1000;

    private final BusinessRepository businessRepository;
    private final EstablishmentRepository establishmentRepository;
    private final EstablishmentSourceRepository sourceRepository;
    private final LegalDistrictRepository districtRepository;
    private final AtomicBoolean running = new AtomicBoolean(false);
    private final ExecutorService executor = Executors.newSingleThreadExecutor(r -> {
        Thread thread = new Thread(r, "registry-file-import");
        thread.setDaemon(true);
        return thread;
    });
    private volatile ImportStatus state = new ImportStatus(false, null, null, null, null, null);

    public RegistryImportServiceImpl(BusinessRepository businessRepository,
                                     EstablishmentRepository establishmentRepository,
                                     EstablishmentSourceRepository sourceRepository,
                                     LegalDistrictRepository districtRepository) {
        this.businessRepository = businessRepository;
        this.establishmentRepository = establishmentRepository;
        this.sourceRepository = sourceRepository;
        this.districtRepository = districtRepository;
    }

    @Override
    public ImportStatus start(String sourceSystem, String filePath) {
        if (!SOURCE_KCOMWEL.equals(sourceSystem) && !SOURCE_SBIZ.equals(sourceSystem)) {
            throw new IllegalArgumentException("지원하지 않는 소스: " + sourceSystem);
        }
        List<Path> files = resolveFiles(sourceSystem, filePath);
        if (files.isEmpty()) {
            throw new IllegalArgumentException("파일이 없습니다: " + filePath);
        }
        if (!running.compareAndSet(false, true)) {
            throw new IllegalStateException("파일 적재가 이미 실행 중입니다.");
        }
        ImportStatus initial = new ImportStatus(true, sourceSystem, LocalDateTime.now().toString(), null, null, null);
        state = initial;
        try {
            executor.submit(() -> {
                try {
                    ImportResult result = runImport(sourceSystem, files);
                    state = new ImportStatus(false, sourceSystem, initial.startedAt(),
                            LocalDateTime.now().toString(), result, null);
                } catch (RuntimeException ex) {
                    log.warn("registry import failed source={}: {}", sourceSystem, ex.toString());
                    state = new ImportStatus(false, sourceSystem, initial.startedAt(),
                            LocalDateTime.now().toString(), null, ex.getMessage());
                } finally {
                    running.set(false);
                }
            });
        } catch (RuntimeException ex) {
            running.set(false);
            state = new ImportStatus(false, sourceSystem, initial.startedAt(), LocalDateTime.now().toString(), null,
                    ex.getMessage());
            throw ex;
        }
        return initial;
    }

    @Override
    public ImportStatus status() {
        return state;
    }

    @PreDestroy
    void shutdown() {
        executor.shutdownNow();
    }

    ImportResult runImport(String sourceSystem, List<Path> files) {
        LegalDistrictAddressParser parser = new LegalDistrictAddressParser(districtRepository.findAll());
        long rows = 0;
        long saved = 0;
        long businessesCreated = 0;
        long skipped = 0;
        for (Path file : files) {
            Counters counters = importFile(sourceSystem, file, parser);
            rows += counters.rows;
            saved += counters.saved;
            businessesCreated += counters.businessesCreated;
            skipped += counters.skipped;
            log.info("registry import file done source={} file={} rows={} saved={}",
                    sourceSystem, file.getFileName(), counters.rows, counters.saved);
        }
        ImportResult result = new ImportResult(sourceSystem, files.size(), rows, saved, businessesCreated, skipped);
        log.info("registry import done source={} files={} rows={} saved={} businessesCreated={} skipped={}",
                sourceSystem, files.size(), rows, saved, businessesCreated, skipped);
        return result;
    }

    private Counters importFile(String sourceSystem, Path file, LegalDistrictAddressParser parser) {
        Counters counters = new Counters();
        Charset charset = detectCharset(file);
        try (var br = Files.newBufferedReader(file, charset);
             var rows = new CsvRows(br)) {
            List<ParsedRow> chunk = new ArrayList<>(CHUNK_SIZE);
            while (rows.hasNext()) {
                Map<String, String> row = normalizeRow(rows.next());
                counters.rows++;
                ParsedRow parsed = SOURCE_SBIZ.equals(sourceSystem) ? mapSbiz(row) : mapKcomwel(row);
                if (parsed == null) {
                    counters.skipped++;
                    continue;
                }
                chunk.add(parsed);
                if (chunk.size() >= CHUNK_SIZE) {
                    processChunk(sourceSystem, chunk, parser, counters);
                    chunk.clear();
                }
            }
            if (!chunk.isEmpty()) {
                processChunk(sourceSystem, chunk, parser, counters);
            }
        } catch (IOException ex) {
            throw new IllegalStateException("CSV 파일을 읽을 수 없습니다: " + file, ex);
        }
        return counters;
    }

    private void processChunk(String sourceSystem, List<ParsedRow> chunk,
                              LegalDistrictAddressParser parser, Counters counters) {
        // 동일 소스 키가 한 청크에 중복될 수 있다(고용/산재 행 등) -> 마지막 행으로 병합한다.
        Map<String, ParsedRow> deduped = new LinkedHashMap<>();
        for (ParsedRow row : chunk) {
            deduped.put(row.sourceKey(), row);
        }
        List<ParsedRow> rows = new ArrayList<>(deduped.values());
        Map<String, BusinessEntity> businessByBizNo = new HashMap<>();
        Set<String> bizNos = new HashSet<>();
        for (ParsedRow row : rows) {
            if (row.bizNo() != null) bizNos.add(row.bizNo());
        }
        if (!bizNos.isEmpty()) {
            for (BusinessEntity b : businessRepository.findByBizNoIn(bizNos)) {
                businessByBizNo.put(b.getBizNo(), b);
            }
            List<BusinessEntity> toCreate = new ArrayList<>();
            for (String bizNo : bizNos) {
                if (businessByBizNo.containsKey(bizNo)) continue;
                ParsedRow first = rows.stream().filter(r -> bizNo.equals(r.bizNo())).findFirst().orElse(null);
                BusinessEntity business = new BusinessEntity(bizNo, first == null ? bizNo : first.name());
                if (first != null) business.setFoundedDate(first.foundedDate());
                toCreate.add(business);
            }
            if (!toCreate.isEmpty()) {
                businessRepository.saveAll(toCreate);
                counters.businessesCreated += toCreate.size();
                for (BusinessEntity b : toCreate) {
                    businessByBizNo.put(b.getBizNo(), b);
                }
            }
        }

        List<String> sourceKeys = rows.stream().map(ParsedRow::sourceKey).distinct().toList();
        Map<String, EstablishmentEntity> existingEst = new HashMap<>();
        for (EstablishmentEntity e : establishmentRepository.findBySourceSystemAndSourceKeyIn(sourceSystem, sourceKeys)) {
            existingEst.put(e.getSourceKey(), e);
        }
        Set<String> existingSourceKeys = new HashSet<>();
        for (EstablishmentSourceEntity s : sourceRepository.findBySourceSystemAndSourceKeyIn(sourceSystem, sourceKeys)) {
            existingSourceKeys.add(s.getSourceKey());
        }

        List<EstablishmentEntity> toSave = new ArrayList<>(rows.size());
        for (ParsedRow row : rows) {
            EstablishmentEntity est = existingEst.get(row.sourceKey());
            if (est == null) {
                est = new EstablishmentEntity(sourceSystem, row.sourceKey(), row.name());
            }
            applyParsed(est, row, parser, businessByBizNo);
            toSave.add(est);
        }
        establishmentRepository.saveAll(toSave);
        counters.saved += toSave.size();

        List<EstablishmentSourceEntity> newSources = new ArrayList<>();
        for (EstablishmentEntity est : toSave) {
            if (!existingSourceKeys.contains(est.getSourceKey()) && est.getId() != null) {
                newSources.add(new EstablishmentSourceEntity(est.getId(), sourceSystem, est.getSourceKey()));
            }
        }
        if (!newSources.isEmpty()) {
            sourceRepository.saveAll(newSources);
        }
    }

    private void applyParsed(EstablishmentEntity est, ParsedRow row, LegalDistrictAddressParser parser,
                             Map<String, BusinessEntity> businessByBizNo) {
        est.setName(row.name());
        est.setBranchName(row.branchName());
        est.setAddressText(row.address());
        est.setPostalCode(row.postalCode());
        est.setBizNo(row.bizNo());
        BusinessEntity business = row.bizNo() == null ? null : businessByBizNo.get(row.bizNo());
        est.setBusinessId(business == null ? null : business.getId());
        if (row.latitude() != null && row.longitude() != null) {
            est.setLatitude(row.latitude());
            est.setLongitude(row.longitude());
            est.setGeocodeStatus("MATCHED");
        }
        est.setIndustrySourceCode(row.industrySourceCode());
        est.setIndustrySourceSystem(row.industrySourceSystem());
        est.setInternalIndustryCode(row.internalIndustryCode());
        est.setSbizSclsCode(row.sbizSclsCode());
        est.setEmployeeCount(row.employeeCount());
        if (row.address() != null && !row.address().isBlank()) {
            parser.parse(row.address()).ifPresent(p -> est.setLegalCode(p.legalCode()));
        }
    }

    private ParsedRow mapKcomwel(Map<String, String> row) {
        String name = trim(col(row, "사업장명"));
        if (name == null || name.isBlank()) return null;
        String bizNo = validBizNo(col(row, "사업자등록번호", "등록번호"));
        String address = trim(col(row, "사업장주소", "주소"));
        String postal = padPostal(col(row, "사업장우편번호", "우편번호"));
        String industryCode = digits(col(row, "고용보험업종코드", "업종코드"));
        String internal = industryCode != null && industryCode.length() == 5 ? industryCode : null;
        String sourceKey = trim(col(row, "사업장관리번호", "관리번호"));
        if (sourceKey == null || sourceKey.isBlank()) {
            sourceKey = md5((bizNo == null ? "" : bizNo) + "|" + name + "|" + (address == null ? "" : address));
        }
        return new ParsedRow(sourceKey, bizNo, name, null, address, postal, null, null,
                industryCode, "KCOMWEL_EMP", internal, null,
                parseInt(col(row, "상시근로자수", "근로자수")), parseDate(col(row, "성립일자")), null);
    }

    private ParsedRow mapSbiz(Map<String, String> row) {
        String name = trim(col(row, "상호명", "상호"));
        if (name == null || name.isBlank()) return null;
        String sourceKey = trim(col(row, "상가업소번호"));
        if (sourceKey == null || sourceKey.isBlank()) {
            sourceKey = md5(name + "|" + trim(col(row, "도로명주소", "지번주소")));
        }
        String address = trim(col(row, "도로명주소"));
        if (address == null || address.isBlank()) address = trim(col(row, "지번주소"));
        String sbizCode = digits(col(row, "상권업종소분류코드", "소분류코드"));
        String ksic = digits(col(row, "표준산업분류코드"));
        String internal = ksic != null && ksic.length() == 5 ? ksic : null;
        return new ParsedRow(sourceKey, null, name, trim(col(row, "지점명")), address,
                padPostal(col(row, "새우편번호", "우편번호")),
                decimal(col(row, "위도")), decimal(col(row, "경도")),
                sbizCode, "SBIZ", internal, sbizCode, null, null, null);
    }

    private List<Path> resolveFiles(String sourceSystem, String filePath) {
        Path path = Path.of(filePath == null || filePath.isBlank()
                ? "/home/ubuntu/sh-platform/filesamples" : filePath);
        if (Files.isRegularFile(path)) {
            return List.of(path);
        }
        if (!Files.isDirectory(path)) {
            return List.of();
        }
        String marker = SOURCE_SBIZ.equals(sourceSystem) ? "상가" : "고용";
        try (Stream<Path> walk = Files.walk(path)) {
            return walk.filter(Files::isRegularFile)
                    .filter(p -> p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".csv"))
                    .filter(p -> p.getFileName().toString().contains(marker))
                    .sorted()
                    .toList();
        } catch (IOException ex) {
            throw new IllegalStateException("파일 경로를 탐색할 수 없습니다: " + filePath, ex);
        }
    }

    private Charset detectCharset(Path file) {
        try (var in = Files.newInputStream(file)) {
            byte[] head = in.readNBytes(65536);
            CharsetDecoder decoder = StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT);
            decoder.decode(java.nio.ByteBuffer.wrap(head));
            return StandardCharsets.UTF_8;
        } catch (CharacterCodingException ex) {
            return Charset.forName("CP949");
        } catch (IOException ex) {
            throw new IllegalStateException("파일을 읽을 수 없습니다: " + file, ex);
        }
    }

    private Map<String, String> normalizeRow(Map<String, String> row) {
        Map<String, String> normalized = new LinkedHashMap<>();
        if (row == null) return normalized;
        for (Map.Entry<String, String> e : row.entrySet()) {
            if (e.getKey() == null) continue;
            normalized.put(e.getKey().trim(), e.getValue());
        }
        return normalized;
    }

    private String col(Map<String, String> row, String... candidates) {
        for (String candidate : candidates) {
            String wanted = normalizeKey(candidate);
            for (Map.Entry<String, String> e : row.entrySet()) {
                if (normalizeKey(e.getKey()).equals(wanted)) return e.getValue();
            }
        }
        for (String candidate : candidates) {
            String wanted = normalizeKey(candidate);
            for (Map.Entry<String, String> e : row.entrySet()) {
                if (normalizeKey(e.getKey()).contains(wanted)) return e.getValue();
            }
        }
        return null;
    }

    private String normalizeKey(String key) {
        return key == null ? "" : key.toLowerCase(Locale.ROOT).replaceAll("\\s+", "");
    }

    private String trim(String v) {
        return v == null || v.isBlank() ? null : v.trim();
    }

    private String digits(String v) {
        if (v == null) return null;
        String d = v.replaceAll("[^0-9]", "");
        return d.isEmpty() ? null : d;
    }

    private String validBizNo(String v) {
        String d = digits(v);
        return d != null && d.length() == 10 ? d : null;
    }

    private String padPostal(String v) {
        String d = digits(v);
        if (d == null) return null;
        if (d.length() < 5) return "0".repeat(5 - d.length()) + d;
        return d.length() > 5 ? d.substring(d.length() - 5) : d;
    }

    private Integer parseInt(String v) {
        String d = digits(v);
        if (d == null) return null;
        try {
            return Integer.parseInt(d);
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private BigDecimal decimal(String v) {
        if (v == null || v.isBlank()) return null;
        try {
            return new BigDecimal(v.trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private LocalDate parseDate(String v) {
        String d = digits(v);
        if (d == null) return null;
        try {
            if (d.length() == 8) return LocalDate.parse(d, java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd"));
            if (d.length() == 6) return LocalDate.parse(d + "01", java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd"));
        } catch (RuntimeException ex) {
            return null;
        }
        return null;
    }

    private String md5(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            return HexFormat.of().formatHex(md.digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("MD5 unavailable", ex);
        }
    }

    private static class Counters {
        long rows;
        long saved;
        long businessesCreated;
        long skipped;
    }

    private record ParsedRow(String sourceKey, String bizNo, String name, String branchName, String address,
                             String postalCode, BigDecimal latitude, BigDecimal longitude,
                             String industrySourceCode, String industrySourceSystem, String internalIndustryCode,
                             String sbizSclsCode, Integer employeeCount, LocalDate foundedDate,
                             String representativeName) {}
}
