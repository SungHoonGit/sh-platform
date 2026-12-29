package com.shplatform.companyinsight.infrastructure.region;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RegionStatRepository extends JpaRepository<RegionStatEntity, Long> {

    @Query("""
            SELECT s FROM RegionStatEntity s
            WHERE s.level = :level
              AND s.avgLatitude BETWEEN :swLat AND :neLat
              AND s.avgLongitude BETWEEN :swLng AND :neLng
            ORDER BY s.companyCount DESC
            """)
    List<RegionStatEntity> findByLevelWithinBounds(@Param("level") String level,
                                                   @Param("swLat") double swLat, @Param("neLat") double neLat,
                                                   @Param("swLng") double swLng, @Param("neLng") double neLng);

    long countByLevel(String level);
}
