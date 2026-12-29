package com.shplatform.companyinsight.domain.region;

import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RegionStatsServiceImpl implements RegionStatsService {

    private static final Logger log = LoggerFactory.getLogger(RegionStatsServiceImpl.class);

    private record LevelSpec(String level, int prefixLen, String zeros) {}

    private static final List<LevelSpec> LEVELS = List.of(
            new LevelSpec("SIDO", 2, "00000000"),
            new LevelSpec("SGG", 5, "00000"),
            new LevelSpec("EMD", 8, "00"));

    private final JdbcTemplate jdbc;

    public RegionStatsServiceImpl(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public int refresh() {
        int total = 0;
        for (LevelSpec spec : LEVELS) {
            jdbc.update("DELETE FROM region_stats WHERE level = ?", spec.level());
            int inserted = jdbc.update("""
                    INSERT INTO region_stats (level, region_code, region_name, company_count, avg_latitude, avg_longitude)
                    SELECT '%s', SUBSTRING(a.legal_code, 1, %d),
                           MAX(d.locallow_nm),
                           COUNT(DISTINCT a.company_id),
                           AVG(COALESCE(a.latitude, p.latitude)),
                           AVG(COALESCE(a.longitude, p.longitude))
                    FROM company_addresses a
                    LEFT JOIN postal_code_centroids p ON p.postal_code = a.postal_code
                    LEFT JOIN legal_districts d ON d.region_cd = CONCAT(SUBSTRING(a.legal_code, 1, %d), '%s')
                    WHERE a.legal_code IS NOT NULL
                    GROUP BY SUBSTRING(a.legal_code, 1, %d)
                    """.formatted(spec.level(), spec.prefixLen(), spec.prefixLen(), spec.zeros(), spec.prefixLen()));
            total += inserted;
            log.info("region stats refreshed level={} rows={}", spec.level(), inserted);
        }
        log.info("region stats refresh done total={}", total);
        return total;
    }
}
