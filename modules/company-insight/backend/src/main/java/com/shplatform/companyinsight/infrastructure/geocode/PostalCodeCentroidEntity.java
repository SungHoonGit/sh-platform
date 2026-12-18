package com.shplatform.companyinsight.infrastructure.geocode;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "postal_code_centroids")
public class PostalCodeCentroidEntity {

    @Id
    @Column(name = "postal_code", length = 10)
    private String postalCode;

    @Column(name = "latitude")
    private BigDecimal latitude;

    @Column(name = "longitude")
    private BigDecimal longitude;

    @Column(name = "source_code", nullable = false, length = 50)
    private String sourceCode;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();

    protected PostalCodeCentroidEntity() {}

    public PostalCodeCentroidEntity(String postalCode, BigDecimal latitude, BigDecimal longitude, String sourceCode) {
        this.postalCode = postalCode;
        this.latitude = latitude;
        this.longitude = longitude;
        this.sourceCode = sourceCode;
        this.updatedAt = LocalDateTime.now();
    }

    public String getPostalCode() { return postalCode; }
    public BigDecimal getLatitude() { return latitude; }
    public BigDecimal getLongitude() { return longitude; }
    public String getSourceCode() { return sourceCode; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
}
