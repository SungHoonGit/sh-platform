package com.shplatform.companyinsight.infrastructure.address;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "company_addresses")
public class CompanyAddressEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "address_type", nullable = false, length = 30)
    private String addressType;

    @Column(name = "address_text", nullable = false, length = 500)
    private String addressText;

    @Column(name = "sido", length = 50)
    private String sido;

    @Column(name = "sigungu", length = 50)
    private String sigungu;

    @Column(name = "road_name", length = 200)
    private String roadName;

    @Column(name = "postal_code", length = 10)
    private String postalCode;

    @Column(name = "latitude")
    private BigDecimal latitude;

    @Column(name = "longitude")
    private BigDecimal longitude;

    @Column(name = "geocode_status", length = 20)
    private String geocodeStatus;

    @Column(name = "geocode_source", length = 50)
    private String geocodeSource;

    @Column(name = "legal_code", length = 10)
    private String legalCode;

    @Column(name = "legal_source", length = 30)
    private String legalSource;

    @Column(name = "legal_matched_at")
    private LocalDateTime legalMatchedAt;

    @Column(name = "is_primary", nullable = false)
    private Boolean isPrimary = Boolean.FALSE;

    @Column(name = "source_code", length = 50)
    private String sourceCode;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();

    public Long getId() { return id; }
    public Long getCompanyId() { return companyId; }
    public String getAddressType() { return addressType; }
    public String getAddressText() { return addressText; }
    public String getPostalCode() { return postalCode; }
    public BigDecimal getLatitude() { return latitude; }
    public BigDecimal getLongitude() { return longitude; }
    public String getGeocodeStatus() { return geocodeStatus; }
    public String getGeocodeSource() { return geocodeSource; }
    public String getLegalCode() { return legalCode; }
    public String getLegalSource() { return legalSource; }
    public LocalDateTime getLegalMatchedAt() { return legalMatchedAt; }
    public void setLegalCode(String legalCode) { this.legalCode = legalCode; }
    public void setLegalSource(String legalSource) { this.legalSource = legalSource; }
    public void setLegalMatchedAt(LocalDateTime legalMatchedAt) { this.legalMatchedAt = legalMatchedAt; }

    /** 법정동 코드를 반영한다. */
    public void applyLegalCode(String code, String source) {
        this.legalCode = code;
        this.legalSource = source;
        this.legalMatchedAt = LocalDateTime.now();
    }
    public Boolean getIsPrimary() { return isPrimary; }
    public String getSourceCode() { return sourceCode; }

    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public void setAddressType(String addressType) { this.addressType = addressType; }
    public void setAddressText(String addressText) { this.addressText = addressText; }
    public void setSido(String sido) { this.sido = sido; }
    public void setSigungu(String sigungu) { this.sigungu = sigungu; }
    public void setRoadName(String roadName) { this.roadName = roadName; }
    public void setPostalCode(String postalCode) { this.postalCode = postalCode; }
    public void setLatitude(BigDecimal latitude) { this.latitude = latitude; }
    public void setLongitude(BigDecimal longitude) { this.longitude = longitude; }
    public void setGeocodeStatus(String geocodeStatus) { this.geocodeStatus = geocodeStatus; }
    public void setGeocodeSource(String geocodeSource) { this.geocodeSource = geocodeSource; }
    public void setIsPrimary(Boolean isPrimary) { this.isPrimary = isPrimary; }
    public void setSourceCode(String sourceCode) { this.sourceCode = sourceCode; }

    /** 지오코딩 성공 좌표를 반영한다. */
    public void markMatched(BigDecimal lat, BigDecimal lng, String source) {
        this.latitude = lat;
        this.longitude = lng;
        this.geocodeStatus = "MATCHED";
        this.geocodeSource = source;
        this.updatedAt = LocalDateTime.now();
    }

    /** 지오코딩 결과 주소를 찾지 못한 경우 실패로 표시한다. */
    public void markFailed() {
        this.geocodeStatus = "FAILED";
        this.updatedAt = LocalDateTime.now();
    }
}
