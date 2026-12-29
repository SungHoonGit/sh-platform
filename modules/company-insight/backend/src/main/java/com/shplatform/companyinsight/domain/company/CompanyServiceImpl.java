package com.shplatform.companyinsight.domain.company;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.shplatform.common.exception.BusinessException;
import com.shplatform.common.exception.ErrorCode;
import com.shplatform.companyinsight.infrastructure.address.CompanyAddressEntity;
import com.shplatform.companyinsight.infrastructure.address.CompanyAddressRepository;
import com.shplatform.companyinsight.infrastructure.company.CompanyEntity;
import com.shplatform.companyinsight.infrastructure.company.CompanyRepository;
import com.shplatform.companyinsight.infrastructure.kcomwel.EmploymentInsuranceRepository;
import com.shplatform.companyinsight.infrastructure.nps.NpsWorkplaceMonthlyEntity;
import com.shplatform.companyinsight.infrastructure.nps.NpsWorkplaceMonthlyRepository;
import com.shplatform.companyinsight.infrastructure.region.RegionStatEntity;
import com.shplatform.companyinsight.infrastructure.region.RegionStatRepository;
import com.shplatform.companyinsight.infrastructure.snapshot.SourceSnapshotEntity;
import com.shplatform.companyinsight.infrastructure.snapshot.SourceSnapshotRepository;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class CompanyServiceImpl implements CompanyService {

    private static final Logger log = LoggerFactory.getLogger(CompanyServiceImpl.class);
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final String SOURCE_NTS = "NTS_BIZ_STATUS";
    private static final String SOURCE_FSC = "FSC_FINANCE";
    private static final int TREND_MONTHS = 24;

    private final CompanyRepository companyRepository;
    private final CompanyAddressRepository addressRepository;
    private final NpsWorkplaceMonthlyRepository npsRepository;
    private final SourceSnapshotRepository snapshotRepository;
    private final EmploymentInsuranceRepository insuranceRepository;
    private final RegionStatRepository regionStatRepository;

    public CompanyServiceImpl(CompanyRepository companyRepository,
                              CompanyAddressRepository addressRepository,
                              NpsWorkplaceMonthlyRepository npsRepository,
                              SourceSnapshotRepository snapshotRepository,
                              EmploymentInsuranceRepository insuranceRepository,
                              RegionStatRepository regionStatRepository) {
        this.companyRepository = companyRepository;
        this.addressRepository = addressRepository;
        this.npsRepository = npsRepository;
        this.snapshotRepository = snapshotRepository;
        this.insuranceRepository = insuranceRepository;
        this.regionStatRepository = regionStatRepository;
    }

    @Override
    public List<CompanySummary> search(String q, String type, int limit) {
        String keyword = q == null ? "" : q.trim();
        if (keyword.isEmpty()) {
            return List.of();
        }
        int size = Math.max(1, Math.min(limit, 50));
        String digits = keyword.replaceAll("[^0-9]", "");
        String normalized = normalizeType(type);
        List<CompanyEntity> companies = findCompanies(keyword, digits, normalized, size);
        return companies.stream().map(this::toSummary).toList();
    }

    private List<CompanyEntity> findCompanies(String keyword, String digits, String normalized, int size) {
        return switch (normalized) {
            case "NAME" -> companyRepository.findByDisplayNameContainingIgnoreCaseOrderByDisplayNameAsc(
                    keyword, PageRequest.of(0, size));
            case "BIZ_NO" -> digits.isEmpty() ? List.of() : companyRepository.findByBizNoContainingOrderByDisplayNameAsc(
                    digits, PageRequest.of(0, size));
            case "INDUSTRY" -> companyRepository.findByIndustryNameContainingIgnoreCaseOrderByDisplayNameAsc(
                    keyword, PageRequest.of(0, size));
            case "ADDRESS" -> companyRepository.searchByAddressText(keyword, PageRequest.of(0, size));
            default -> searchAll(keyword, digits, size);
        };
    }

    private List<CompanyEntity> searchAll(String keyword, String digits, int size) {
        Map<Long, CompanyEntity> merged = new LinkedHashMap<>();
        companyRepository.findByDisplayNameContainingIgnoreCaseOrderByDisplayNameAsc(keyword, PageRequest.of(0, size))
                .forEach(c -> merged.putIfAbsent(c.getId(), c));
        if (!digits.isEmpty()) {
            companyRepository.findByBizNoContainingOrderByDisplayNameAsc(digits, PageRequest.of(0, size))
                    .forEach(c -> merged.putIfAbsent(c.getId(), c));
        }
        companyRepository.findByIndustryNameContainingIgnoreCaseOrderByDisplayNameAsc(keyword, PageRequest.of(0, size))
                .forEach(c -> merged.putIfAbsent(c.getId(), c));
        if (merged.size() < size) {
            companyRepository.searchByAddressText(keyword, PageRequest.of(0, size))
                    .forEach(c -> merged.putIfAbsent(c.getId(), c));
        }
        return merged.values().stream()
                .sorted(java.util.Comparator.comparing(CompanyEntity::getDisplayName,
                        java.util.Comparator.nullsLast(String::compareTo)))
                .limit(size)
                .toList();
    }

    @Override
    public CompanyDetail get(Long id) {
        CompanyEntity e = companyRepository.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Company not found: " + id));
        return toDetail(e);
    }

    @Override
    public List<CompanyMapPoint> mapPoints(double swLat, double swLng, double neLat, double neLng, int limit) {
        int size = Math.max(1, Math.min(limit, 500));
        return companyRepository.findMapPoints(swLat, swLng, neLat, neLng, size).stream()
                .map(this::toMapPoint)
                .toList();
    }

    @Override
    public List<CompanyMapCluster> mapClusters(double swLat, double swLng, double neLat, double neLng, int zoom) {
        String level;
        int prefixLen;
        String zeros;
        if (zoom <= 8) {
            level = "SIDO";
            prefixLen = 2;
            zeros = "00000000";
        } else if (zoom <= 11) {
            level = "SGG";
            prefixLen = 5;
            zeros = "00000";
        } else {
            level = "EMD";
            prefixLen = 8;
            zeros = "00";
        }
        String clusterLevel = level;
        if (regionStatRepository.countByLevel(level) > 0) {
            return regionStatRepository.findByLevelWithinBounds(level, swLat, neLat, swLng, neLng).stream()
                    .map(s -> new CompanyMapCluster(clusterLevel, s.getRegionCode(),
                            s.getRegionName() == null || s.getRegionName().isBlank() ? s.getRegionCode() : s.getRegionName(),
                            s.getCompanyCount(),
                            s.getAvgLatitude() == null ? null : s.getAvgLatitude().doubleValue(),
                            s.getAvgLongitude() == null ? null : s.getAvgLongitude().doubleValue()))
                    .toList();
        }
        return companyRepository.findLegalClusters(swLat, swLng, neLat, neLng, prefixLen, zeros).stream()
                .map(r -> toMapCluster(clusterLevel, r))
                .toList();
    }

    private CompanyMapCluster toMapCluster(String level, Object[] r) {
        return new CompanyMapCluster(
                level,
                (String) r[0],
                r[4] == null ? (String) r[0] : (String) r[4],
                ((Number) r[1]).longValue(),
                r[2] == null ? null : ((Number) r[2]).doubleValue(),
                r[3] == null ? null : ((Number) r[3]).doubleValue());
    }

    @Override
    public List<CompanyMapPoint> searchMapPoints(String q, String type, int limit) {
        String keyword = q == null ? "" : q.trim();
        if (keyword.isEmpty()) {
            return List.of();
        }
        int size = Math.max(1, Math.min(limit, 500));
        String digits = keyword.replaceAll("[^0-9]", "");
        String normalized = normalizeType(type);
        if (!"ADDRESS".equals(normalized) && !"ALL".equals(normalized)) {
            List<Long> ids = findCompanies(keyword, digits, normalized, size).stream().map(CompanyEntity::getId).toList();
            if (ids.isEmpty()) {
                return List.of();
            }
            return companyRepository.findMapPointsByCompanyIds(ids).stream().map(this::toMapPoint).toList();
        }
        return companyRepository.searchMapPoints(keyword, digits, normalized, size).stream()
                .map(this::toMapPoint)
                .toList();
    }

    private CompanyMapPoint toMapPoint(Object[] r) {
        String addressText = (String) r[4];
        return new CompanyMapPoint(
                ((Number) r[0]).longValue(),
                (String) r[1],
                ((Number) r[2]).doubleValue(),
                ((Number) r[3]).doubleValue(),
                addressText,
                buildingKey(addressText),
                (String) r[5],
                (String) r[6],
                r[7] == null ? null : ((Number) r[7]).intValue());
    }

    private String buildingKey(String addressText) {
        if (addressText == null || addressText.isBlank()) return null;
        return addressText.replaceAll("\\s+", "").toLowerCase(Locale.ROOT);
    }

    private String normalizeType(String type) {
        String value = type == null ? "" : type.trim().toUpperCase();
        return switch (value) {
            case "NAME", "BIZ_NO", "ADDRESS", "INDUSTRY" -> value;
            default -> "ALL";
        };
    }

    private CompanySummary toSummary(CompanyEntity e) {
        return new CompanySummary(e.getId(), e.getDisplayName(), e.getBizNo(), e.getCompanyStatus(), e.getIndustryName());
    }

    private CompanyDetail toDetail(CompanyEntity e) {
        Long id = e.getId();
        return new CompanyDetail(e.getId(), e.getDisplayName(), e.getBizNo(), e.getCorpRegNo(), e.getDartCorpCode(),
                e.getRepresentativeName(), e.getCompanyStatus(),
                e.getFoundedDate() == null ? null : e.getFoundedDate().toString(),
                e.getEmployeeCount(), e.getIndustryName(),
                addresses(id), employmentTrend(id), businessStatus(id), financial(id), insuranceCoverage(id));
    }

    private List<InsuranceCoverage> insuranceCoverage(Long companyId) {
        return insuranceRepository.findByCompanyIdOrderByInsuranceTypeAsc(companyId).stream()
                .map(i -> new InsuranceCoverage(i.getInsuranceType(), i.getWorkplaceName(), i.getPermanentCount(),
                        i.getAddressText(), i.getEstablishedDate(), i.getJoinType()))
                .toList();
    }

    private List<CompanyAddressView> addresses(Long companyId) {
        List<CompanyAddressEntity> stored = addressRepository.findByCompanyIdOrderByIsPrimaryDescIdAsc(companyId);
        Map<String, CompanyAddressEntity> storedByKey = new LinkedHashMap<>();
        for (CompanyAddressEntity a : stored) {
            String key = normalizeAddress(a.getAddressText());
            if (key.isEmpty()) continue;
            storedByKey.merge(key, a, CompanyServiceImpl::pickAddress);
        }
        List<NpsWorkplaceMonthlyEntity> workplaces = npsRepository.findLatestWorkplaces(companyId);
        if (workplaces.isEmpty()) {
            return storedByKey.values().stream()
                    .map(a -> toAddressView(a, null, Boolean.TRUE.equals(a.getIsPrimary())))
                    .toList();
        }
        Map<String, CompanyAddressView> result = new LinkedHashMap<>();
        for (NpsWorkplaceMonthlyEntity n : workplaces) {
            String key = normalizeAddress(n.getAddressText());
            if (key.isEmpty() || result.containsKey(key)) continue;
            CompanyAddressEntity match = storedByKey.get(key);
            String postalCode = n.getPostalCode() == null || n.getPostalCode().isBlank()
                    ? (match == null ? null : match.getPostalCode()) : n.getPostalCode();
            boolean primary = result.isEmpty();
            if (match == null) {
                result.put(key, new CompanyAddressView("WORKPLACE", n.getAddressText(), n.getWorkplaceName(),
                        postalCode, null, null, null, primary));
            } else {
                result.put(key, new CompanyAddressView(match.getAddressType(), match.getAddressText(),
                        n.getWorkplaceName(), postalCode, toDouble(match.getLatitude()),
                        toDouble(match.getLongitude()), match.getGeocodeSource(), primary));
            }
        }
        for (Map.Entry<String, CompanyAddressEntity> entry : storedByKey.entrySet()) {
            if (result.containsKey(entry.getKey())) continue;
            CompanyAddressEntity a = entry.getValue();
            result.put(entry.getKey(), toAddressView(a, null, result.isEmpty() && Boolean.TRUE.equals(a.getIsPrimary())));
        }
        return new ArrayList<>(result.values());
    }

    private CompanyAddressView toAddressView(CompanyAddressEntity a, String workplaceName, boolean primary) {
        return new CompanyAddressView(a.getAddressType(), a.getAddressText(), workplaceName,
                a.getPostalCode(), toDouble(a.getLatitude()), toDouble(a.getLongitude()),
                a.getGeocodeSource(), primary);
    }

    private static CompanyAddressEntity pickAddress(CompanyAddressEntity a, CompanyAddressEntity b) {
        boolean aHasCoords = a.getLatitude() != null && a.getLongitude() != null;
        boolean bHasCoords = b.getLatitude() != null && b.getLongitude() != null;
        if (aHasCoords != bHasCoords) return aHasCoords ? a : b;
        return Boolean.TRUE.equals(a.getIsPrimary()) ? a : b;
    }

    private static String normalizeAddress(String value) {
        return value == null ? "" : value.replaceAll("\\s+", "").toLowerCase(Locale.ROOT);
    }

    private Double toDouble(java.math.BigDecimal value) {
        return value == null ? null : value.doubleValue();
    }

    private List<EmploymentPoint> employmentTrend(Long companyId) {
        Map<String, EmploymentPoint> byMonth = new LinkedHashMap<>();
        for (NpsWorkplaceMonthlyEntity m : npsRepository.findTop60ByCompanyIdOrderByReferenceYyyymmDescIdDesc(companyId)) {
            byMonth.merge(m.getReferenceYyyymm(), new EmploymentPoint(m.getReferenceYyyymm(), m.getEmployeeCount(),
                    m.getSubscriberCount(), m.getNewJoinCount(), m.getLostJoinCount(), m.getMonthlyCharge()),
                    CompanyServiceImpl::mergePoint);
        }
        return byMonth.values().stream().limit(TREND_MONTHS).toList();
    }

    private static EmploymentPoint mergePoint(EmploymentPoint a, EmploymentPoint b) {
        return new EmploymentPoint(a.referenceYyyymm(), sum(a.employeeCount(), b.employeeCount()),
                sum(a.subscriberCount(), b.subscriberCount()), sum(a.newJoinCount(), b.newJoinCount()),
                sum(a.lostJoinCount(), b.lostJoinCount()), sum(a.monthlyCharge(), b.monthlyCharge()));
    }

    private static Integer sum(Integer a, Integer b) {
        return a == null ? b : b == null ? a : a + b;
    }

    private static Long sum(Long a, Long b) {
        return a == null ? b : b == null ? a : a + b;
    }

    private BusinessStatus businessStatus(Long companyId) {
        return latestSnapshot(companyId, SOURCE_NTS).map(s -> {
            JsonNode n = parse(s.getPayloadJson());
            if (n == null) return null;
            return new BusinessStatus(
                    text(n, "b_stt"), text(n, "tax_type"), text(n, "tax_type_cd"),
                    text(n, "end_dt"), text(n, "tax_type_change_dt"),
                    s.getCollectedAt() == null ? null : s.getCollectedAt().toString());
        }).orElse(null);
    }

    private FinancialInfo financial(Long companyId) {
        return latestSnapshot(companyId, SOURCE_FSC).map(s -> {
            JsonNode n = parse(s.getPayloadJson());
            if (n == null) return null;
            Map<String, Object> fields = new LinkedHashMap<>();
            Iterator<Map.Entry<String, JsonNode>> it = n.fields();
            while (it.hasNext()) {
                Map.Entry<String, JsonNode> entry = it.next();
                JsonNode v = entry.getValue();
                if (v == null || v.isNull()) continue;
                String value = v.isValueNode() ? v.asText() : v.toString();
                if (value.isBlank()) continue;
                fields.put(entry.getKey(), v.isValueNode() ? v.asText() : MAPPER.convertValue(v, Object.class));
            }
            String bizYear = parseBizYear(s.getSnapshotKey());
            String year = text(n, "bizYear");
            return new FinancialInfo(year.isEmpty() ? bizYear : year, text(n, "fnclDcdNm"), text(n, "basDt"),
                    s.getCollectedAt() == null ? null : s.getCollectedAt().toString(), fields);
        }).orElse(null);
    }

    private String parseBizYear(String snapshotKey) {
        if (snapshotKey == null) return "";
        String[] parts = snapshotKey.split("-");
        return parts.length > 1 ? parts[1] : "";
    }

    private java.util.Optional<SourceSnapshotEntity> latestSnapshot(Long companyId, String sourceCode) {
        return snapshotRepository.findByCompanyIdAndSourceCodeOrderByCollectedAtDesc(companyId, sourceCode)
                .stream().findFirst();
    }

    private JsonNode parse(String json) {
        if (json == null || json.isBlank()) return null;
        try {
            return MAPPER.readTree(json);
        } catch (Exception ex) {
            log.warn("snapshot payload parse failed: {}", ex.toString());
            return null;
        }
    }

    private String text(JsonNode n, String field) {
        JsonNode v = n.path(field);
        return v.isMissingNode() || v.isNull() ? "" : v.asText("");
    }
}
