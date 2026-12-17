package com.shplatform.companyinsight.domain.nps;

import com.shplatform.companyinsight.infrastructure.address.CompanyAddressEntity;
import com.shplatform.companyinsight.infrastructure.address.CompanyAddressRepository;
import com.shplatform.companyinsight.infrastructure.company.CompanyEntity;
import com.shplatform.companyinsight.infrastructure.company.CompanyRepository;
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
import java.util.Locale;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NpsImportServiceImpl implements NpsImportService {
    private static final Logger log = LoggerFactory.getLogger(NpsImportServiceImpl.class);
    private static final Charset MS949 = Charset.forName("MS949");

    private final NpsWorkplaceMonthlyRepository npsRepository;
    private final CompanyRepository companyRepository;
    private final CompanyAddressRepository addressRepository;

    public NpsImportServiceImpl(NpsWorkplaceMonthlyRepository npsRepository,
                                CompanyRepository companyRepository,
                                CompanyAddressRepository addressRepository) {
        this.npsRepository = npsRepository;
        this.companyRepository = companyRepository;
        this.addressRepository = addressRepository;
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
            String line;
            while ((line = br.readLine()) != null) {
                if (line.isBlank()) continue;
                total++;
                try {
                    String[] cols = line.split(",", -1);
                    String bizNo = digits(get(cols, idx, "사업자등록번호", "사업장등록번호", "bizno"));
                    String name = text(get(cols, idx, "사업장명", "사업장명칭", "업체명", "name"));
                    if (name.isBlank()) { skipped++; continue; }
                    String norm = normalize(name);
                    String ref = (referenceYyyymm != null && !referenceYyyymm.isBlank()) ? referenceYyyymm : "000000";
                    if (bizNo != null && npsRepository.existsByBizNoAndReferenceYyyymmAndWorkplaceNameNorm(bizNo, ref, norm)) {
                        skipped++; continue;
                    }
                    NpsWorkplaceMonthlyEntity e = new NpsWorkplaceMonthlyEntity();
                    String addressText = text(get(cols, idx, "사업장주소", "주소", "address"));
                    String postalCode = digits(get(cols, idx, "우편번호", "zip"));
                    e.setBizNo(bizNo);
                    e.setWorkplaceName(name);
                    e.setWorkplaceNameNorm(norm);
                    e.setAddressText(addressText);
                    e.setPostalCode(postalCode);
                    e.setEmployeeCount(toInt(get(cols, idx, "가입자수", "직원수", "employee")));
                    e.setSubscriberCount(toInt(get(cols, idx, "가입자수", "subscriber")));
                    e.setMonthlyCharge(toLong(get(cols, idx, "당월고지금액", "고지금액", "charge")));
                    e.setNewJoinCount(toInt(get(cols, idx, "신규취득자수", "신규")));
                    e.setLostJoinCount(toInt(get(cols, idx, "상실가입자수", "상실")));
                    e.setReferenceYyyymm(ref);
                    e.setSourceFileName(path.getFileName().toString());
                    Long companyId = resolveCompanyId(bizNo, name);
                    e.setCompanyId(companyId);
                    npsRepository.save(e);
                    upsertWorkplaceAddress(companyId, addressText, postalCode);
                    inserted++;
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
        return companyRepository.findFirstByBizNo(bizNo)
                .map(CompanyEntity::getId)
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
