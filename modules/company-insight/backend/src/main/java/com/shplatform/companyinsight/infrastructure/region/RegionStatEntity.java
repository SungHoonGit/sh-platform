package com.shplatform.companyinsight.infrastructure.region;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "region_stats")
public class RegionStatEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "level", nullable = false, length = 10)
    private String level;

    @Column(name = "region_code", nullable = false, length = 10)
    private String regionCode;

    @Column(name = "region_name", length = 100)
    private String regionName;

    @Column(name = "company_count", nullable = false)
    private long companyCount;

    @Column(name = "avg_latitude")
    private BigDecimal avgLatitude;

    @Column(name = "avg_longitude")
    private BigDecimal avgLongitude;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();

    protected RegionStatEntity() {}

    public RegionStatEntity(String level, String regionCode, String regionName, long companyCount,
                            BigDecimal avgLatitude, BigDecimal avgLongitude) {
        this.level = level;
        this.regionCode = regionCode;
        this.regionName = regionName;
        this.companyCount = companyCount;
        this.avgLatitude = avgLatitude;
        this.avgLongitude = avgLongitude;
        this.updatedAt = LocalDateTime.now();
    }

    public String getLevel() { return level; }
    public String getRegionCode() { return regionCode; }
    public String getRegionName() { return regionName; }
    public long getCompanyCount() { return companyCount; }
    public BigDecimal getAvgLatitude() { return avgLatitude; }
    public BigDecimal getAvgLongitude() { return avgLongitude; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
}
