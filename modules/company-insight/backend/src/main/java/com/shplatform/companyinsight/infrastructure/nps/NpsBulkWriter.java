package com.shplatform.companyinsight.infrastructure.nps;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 대용량 NPS 스냅샷을 페이지 단위로 일괄 적재한다.
 */
@Component
public class NpsBulkWriter {

    private final JdbcTemplate jdbc;

    public NpsBulkWriter(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * 한 페이지의 NPS 행을 회사·주소와 함께 적재한다.
     *
     * @param rows NPS 원천 행 목록
     * @return 페이지 적재 결과
     */
    @Transactional
    public WriteResult writePage(List<NpsApiClient.NpsRow> rows) {
        int total = rows.size();
        List<NormalizedRow> valid = new ArrayList<>();
        for (NpsApiClient.NpsRow row : rows) {
            String name = truncate(clean(row.workplaceName()), 255);
            if (name.isBlank()) {
                continue;
            }
            String bizNo = truncate(digits(row.bizNo()), 10);
            String ref = row.referenceYyyymm() != null && row.referenceYyyymm().length() == 6
                    ? row.referenceYyyymm() : "000000";
            valid.add(new NormalizedRow(
                    bizNo,
                    name,
                    truncate(normalize(name), 255),
                    truncate(clean(row.addressText()), 500),
                    truncate(digits(row.postalCode()), 10),
                    truncate(digits(row.legalCode()), 10),
                    row.subscriberCount(),
                    row.monthlyCharge(),
                    row.newJoinCount(),
                    row.lostJoinCount(),
                    ref,
                    truncate(row.sourceFileName(), 255)));
        }

        Map<String, String> firstNames = new LinkedHashMap<>();
        Set<String> bizNos = new HashSet<>();
        for (NormalizedRow row : valid) {
            if (row.bizNo() != null) {
                bizNos.add(row.bizNo());
                firstNames.putIfAbsent(row.bizNo(), row.workplaceName());
            }
        }
        Map<String, Long> companyIds = loadCompanyIds(bizNos);
        List<String> missingBizNos = bizNos.stream().filter(bizNo -> !companyIds.containsKey(bizNo)).toList();
        if (!missingBizNos.isEmpty()) {
            LocalDateTime now = LocalDateTime.now();
            Timestamp ts = Timestamp.valueOf(now);
            List<Object[]> companyArgs = new ArrayList<>(missingBizNos.size());
            for (String bizNo : missingBizNos) {
                companyArgs.add(new Object[] {"biz-" + bizNo, firstNames.get(bizNo), bizNo, ts, ts, ts});
            }
            jdbc.batchUpdate("""
                    INSERT IGNORE INTO companies
                    (company_key, display_name, biz_no, source_updated_at, created_at, updated_at)
                    VALUES (?, ?, ?, ?, ?, ?)
                    """, companyArgs);
            companyIds.putAll(loadCompanyIds(new HashSet<>(missingBizNos)));
        }

        LocalDateTime now = LocalDateTime.now();
        Timestamp ts = Timestamp.valueOf(now);
        int inserted = 0;
        if (!valid.isEmpty()) {
            List<Object[]> args = new ArrayList<>(valid.size());
            for (NormalizedRow row : valid) {
                Long companyId = row.bizNo() == null ? null : companyIds.get(row.bizNo());
                args.add(new Object[] {
                        companyId, row.bizNo(), row.workplaceName(), row.workplaceNameNorm(),
                        nullIfBlank(row.addressText()), nullIfBlank(row.postalCode()), row.legalCode(),
                        row.subscriberCount(), row.subscriberCount(), row.monthlyCharge(),
                        row.newJoinCount(), row.lostJoinCount(), row.referenceYyyymm(),
                        row.sourceFileName(), ts, ts
                });
            }
            int[] counts = jdbc.batchUpdate("""
                    INSERT IGNORE INTO nps_workplace_monthly
                    (company_id, biz_no, workplace_name, workplace_name_norm, address_text, postal_code, legal_code,
                     employee_count, subscriber_count, monthly_charge, new_join_count, lost_join_count,
                     reference_yyyymm, source_file_name, collected_at, created_at)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """, args);
            for (int count : counts) {
                if (count > 0) inserted += count;
            }
        }
        int addressesInserted = insertAddresses(valid, companyIds, ts);
        return new WriteResult(total, inserted, Math.max(0, total - inserted), 0,
                missingBizNos.size(), addressesInserted);
    }

    private int insertAddresses(List<NormalizedRow> rows, Map<String, Long> companyIds, Timestamp ts) {
        Set<Long> companyIdsWithAddress = new HashSet<>();
        Map<Long, Set<String>> existing = new HashMap<>();
        List<AddressRow> candidates = new ArrayList<>();
        for (NormalizedRow row : rows) {
            if (row.bizNo() == null || row.addressText().isBlank()) continue;
            Long companyId = companyIds.get(row.bizNo());
            if (companyId == null) continue;
            candidates.add(new AddressRow(companyId, row.addressText(), row.postalCode(), row.legalCode()));
        }
        if (candidates.isEmpty()) return 0;

        Set<Long> ids = new HashSet<>();
        for (AddressRow row : candidates) ids.add(row.companyId());
        String in = String.join(",", Collections.nCopies(ids.size(), "?"));
        Object[] idArgs = ids.toArray();
        jdbc.query("SELECT DISTINCT company_id FROM company_addresses WHERE company_id IN (" + in + ")",
                ps -> {
                    int i = 1;
                    for (Object id : idArgs) ps.setLong(i++, ((Number) id).longValue());
                },
                rs -> {
                    companyIdsWithAddress.add(rs.getLong(1));
                });
        jdbc.query("SELECT company_id, address_text FROM company_addresses WHERE address_type = 'WORKPLACE' "
                        + "AND company_id IN (" + in + ")",
                ps -> {
                    int i = 1;
                    for (Object id : idArgs) ps.setLong(i++, ((Number) id).longValue());
                },
                rs -> {
                    existing.computeIfAbsent(rs.getLong(1), key -> new HashSet<>()).add(rs.getString(2));
                });

        List<Object[]> args = new ArrayList<>();
        for (AddressRow row : candidates) {
            Set<String> texts = existing.computeIfAbsent(row.companyId(), key -> new HashSet<>());
            if (!texts.add(row.addressText())) continue;
            boolean primary = !companyIdsWithAddress.contains(row.companyId());
            if (primary) companyIdsWithAddress.add(row.companyId());
            args.add(new Object[] {
                    row.companyId(), row.addressText(), nullIfBlank(row.postalCode()), row.legalCode(),
                    row.legalCode() == null ? null : "NPS", row.legalCode() == null ? null : ts,
                    primary ? 1 : 0, ts, ts
            });
        }
        if (args.isEmpty()) return 0;
        int[] counts = jdbc.batchUpdate("""
                INSERT INTO company_addresses
                (company_id, address_type, address_text, postal_code, legal_code, legal_source, legal_matched_at,
                 geocode_status, source_code, is_primary, created_at, updated_at)
                VALUES (?, 'WORKPLACE', ?, ?, ?, ?, ?, 'PENDING', 'NPS', ?, ?, ?)
                """, args);
        int inserted = 0;
        for (int count : counts) if (count > 0) inserted += count;
        return inserted;
    }

    private Map<String, Long> loadCompanyIds(Set<String> bizNos) {
        Map<String, Long> result = new HashMap<>();
        if (bizNos.isEmpty()) return result;
        List<String> values = new ArrayList<>(bizNos);
        String in = String.join(",", Collections.nCopies(values.size(), "?"));
        jdbc.query("SELECT id, biz_no FROM companies WHERE biz_no IN (" + in + ") ORDER BY id ASC",
                ps -> {
                    int i = 1;
                    for (String bizNo : values) ps.setString(i++, bizNo);
                },
                rs -> {
                    result.putIfAbsent(rs.getString(2), rs.getLong(1));
                });
        return result;
    }

    private String clean(String value) {
        return value == null ? "" : value.trim();
    }

    private String digits(String value) {
        if (value == null) return null;
        String digits = value.replaceAll("[^0-9]", "");
        return digits.isEmpty() ? null : digits;
    }

    private String normalize(String value) {
        return value == null ? "" : value.toLowerCase(Locale.ROOT)
                .replaceAll("\\s+", "")
                .replaceAll("[()\\[\\]{}\\-_/.,]", "");
    }

    private String truncate(String value, int max) {
        if (value == null) return null;
        return value.length() > max ? value.substring(0, max) : value;
    }

    private String nullIfBlank(String value) {
        return value == null || value.isBlank() ? null : value;
    }

    public record WriteResult(int total, int inserted, int skipped, int failed, int companiesCreated,
                              int addressesCreated) {}

    private record NormalizedRow(String bizNo, String workplaceName, String workplaceNameNorm,
                                 String addressText, String postalCode, String legalCode, Integer subscriberCount,
                                 Long monthlyCharge, Integer newJoinCount, Integer lostJoinCount,
                                 String referenceYyyymm, String sourceFileName) {}

    private record AddressRow(Long companyId, String addressText, String postalCode, String legalCode) {}
}
