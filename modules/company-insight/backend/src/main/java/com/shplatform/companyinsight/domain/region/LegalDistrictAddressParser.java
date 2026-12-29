package com.shplatform.companyinsight.domain.region;

import com.shplatform.companyinsight.infrastructure.region.LegalDistrictEntity;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 주소 텍스트를 법정동 마스터와 매칭해 최하위 단위 코드를 찾는다.
 * 시도→시군구→읍면동→리 순으로 긴 이름부터 매칭하며, 찾지 못한 단계는 상위 단계 코드를 반환한다.
 */
public class LegalDistrictAddressParser {

    private final Map<String, LegalDistrictEntity> sidoByName = new HashMap<>();
    private final Map<String, List<String>> sggNamesBySido = new HashMap<>();
    private final Map<String, LegalDistrictEntity> sggByKey = new HashMap<>();
    private final Map<String, List<String>> emdNamesBySgg = new HashMap<>();
    private final Map<String, LegalDistrictEntity> emdByKey = new HashMap<>();
    private final Map<String, List<String>> emdNamesBySido = new HashMap<>();
    private final Map<String, LegalDistrictEntity> emdBySidoKey = new HashMap<>();
    private final Map<String, List<String>> riNamesByEmd = new HashMap<>();
    private final Map<String, LegalDistrictEntity> riByKey = new HashMap<>();

    public LegalDistrictAddressParser(List<LegalDistrictEntity> districts) {
        for (LegalDistrictEntity d : districts) {
            String name = d.getLocallowNm() == null ? "" : d.getLocallowNm().trim();
            if (name.isEmpty() || d.getRegionCd() == null) continue;
            if (isSido(d)) {
                sidoByName.putIfAbsent(name, d);
                String alias = stripSuffix(name);
                if (!alias.equals(name)) sidoByName.putIfAbsent(alias, d);
            } else if (isSgg(d)) {
                String key = d.getSidoCd() + "|" + name;
                sggByKey.putIfAbsent(key, d);
                sggNamesBySido.computeIfAbsent(d.getSidoCd(), k -> new ArrayList<>()).add(name);
            } else if (isEmd(d)) {
                String sggPrefix = d.getRegionCd().substring(0, Math.min(5, d.getRegionCd().length()));
                emdByKey.putIfAbsent(sggPrefix + "|" + name, d);
                emdNamesBySgg.computeIfAbsent(sggPrefix, k -> new ArrayList<>()).add(name);
                String sidoKey = d.getSidoCd() + "|" + name;
                emdBySidoKey.putIfAbsent(sidoKey, d);
                emdNamesBySido.computeIfAbsent(d.getSidoCd(), k -> new ArrayList<>()).add(name);
            } else if (isRi(d)) {
                String emdPrefix = d.getRegionCd().substring(0, Math.min(8, d.getRegionCd().length()));
                riByKey.putIfAbsent(emdPrefix + "|" + name, d);
                riNamesByEmd.computeIfAbsent(emdPrefix, k -> new ArrayList<>()).add(name);
            }
        }
        sggNamesBySido.values().forEach(LegalDistrictAddressParser::sortLongestFirst);
        emdNamesBySgg.values().forEach(LegalDistrictAddressParser::sortLongestFirst);
        emdNamesBySido.values().forEach(LegalDistrictAddressParser::sortLongestFirst);
        riNamesByEmd.values().forEach(LegalDistrictAddressParser::sortLongestFirst);
    }

    /**
     * 주소에서 가장 깊은 단계의 법정동 코드를 찾는다.
     *
     * @param address 주소 텍스트
     * @return 매칭 결과(없으면 empty)
     */
    public Optional<Parsed> parse(String address) {
        if (address == null || address.isBlank()) return Optional.empty();
        String text = address.trim().replaceAll("\\s+", " ");

        LegalDistrictEntity sido = null;
        String sidoName = null;
        int sidoIdx = -1;
        for (Map.Entry<String, LegalDistrictEntity> e : sidoByName.entrySet()) {
            int idx = text.indexOf(e.getKey());
            if (idx >= 0 && (sidoName == null || e.getKey().length() > sidoName.length())) {
                sido = e.getValue();
                sidoName = e.getKey();
                sidoIdx = idx;
            }
        }
        if (sido == null) return Optional.empty();
        final String sidoCd = sido.getSidoCd();

        LegalDistrictEntity best = sido;
        int cursor = sidoIdx + sidoName.length();

        LegalDistrictEntity sgg = findIn(text, sggNamesBySido.getOrDefault(sido.getSidoCd(), List.of()), cursor,
                name -> sggByKey.get(sidoCd + "|" + name));
        if (sgg != null) {
            best = sgg;
            cursor = text.indexOf(sgg.getLocallowNm(), cursor) + sgg.getLocallowNm().length();
        }

        LegalDistrictEntity emd;
        if (isSgg(best)) {
            String prefix = best.getRegionCd().substring(0, 5);
            emd = findIn(text, emdNamesBySgg.getOrDefault(prefix, List.of()), cursor,
                    name -> emdByKey.get(prefix + "|" + name));
        } else {
            emd = findIn(text, emdNamesBySido.getOrDefault(sido.getSidoCd(), List.of()), cursor,
                    name -> emdBySidoKey.get(sidoCd + "|" + name));
        }
        if (emd != null) {
            best = emd;
            cursor = text.indexOf(emd.getLocallowNm(), Math.max(0, cursor)) + emd.getLocallowNm().length();
            LegalDistrictEntity ri = findIn(text, riNamesByEmd.getOrDefault(emd.getRegionCd().substring(0, 8), List.of()),
                    cursor, name -> riByKey.get(emd.getRegionCd().substring(0, 8) + "|" + name));
            if (ri != null) best = ri;
        }
        return Optional.of(new Parsed(best.getRegionCd(), levelOf(best)));
    }

    private LegalDistrictEntity findIn(String text, List<String> names, int from,
                                       java.util.function.Function<String, LegalDistrictEntity> lookup) {
        for (String name : names) {
            if (text.indexOf(name, Math.max(0, from)) >= 0) {
                LegalDistrictEntity found = lookup.apply(name);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static void sortLongestFirst(List<String> names) {
        names.sort(Comparator.comparingInt(String::length).reversed());
    }

    private static String stripSuffix(String name) {
        for (String suffix : List.of("특별자치시", "특별시", "광역시", "특별자치도")) {
            if (name.endsWith(suffix) && name.length() > suffix.length()) {
                return name.substring(0, name.length() - suffix.length());
            }
        }
        return name;
    }

    private static boolean isSido(LegalDistrictEntity d) {
        return isZero(d.getSggCd()) && isZero3(d.getUmdCd()) && isZero2(d.getRiCd());
    }

    private static boolean isSgg(LegalDistrictEntity d) {
        return !isSido(d) && isZero3(d.getUmdCd()) && isZero2(d.getRiCd());
    }

    private static boolean isEmd(LegalDistrictEntity d) {
        return !isZero3(d.getUmdCd()) && isZero2(d.getRiCd());
    }

    private static boolean isRi(LegalDistrictEntity d) {
        return !isZero2(d.getRiCd());
    }

    private static boolean isZero(String v) { return "000".equals(v); }
    private static boolean isZero3(String v) { return "000".equals(v); }
    private static boolean isZero2(String v) { return "00".equals(v); }

    private static String levelOf(LegalDistrictEntity d) {
        if (isRi(d)) return "RI";
        if (isEmd(d)) return "EMD";
        if (isSgg(d)) return "SGG";
        return "SIDO";
    }

    public record Parsed(String legalCode, String level) {}
}
