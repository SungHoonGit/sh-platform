package com.shplatform.companyinsight.infrastructure.registry;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "establishments")
public class EstablishmentEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "business_id")
    private Long businessId;

    @Column(name = "biz_no", length = 10)
    private String bizNo;

    @Column(name = "name", nullable = false, length = 255)
    private String name;

    @Column(name = "branch_name", length = 100)
    private String branchName;

    @Column(name = "address_text", length = 500)
    private String addressText;

    @Column(name = "postal_code", length = 10)
    private String postalCode;

    @Column(name = "legal_code", length = 10)
    private String legalCode;

    @Column(name = "latitude")
    private BigDecimal latitude;

    @Column(name = "longitude")
    private BigDecimal longitude;

    @Column(name = "geocode_status", length = 20)
    private String geocodeStatus;

    @Column(name = "industry_source_code", length = 20)
    private String industrySourceCode;

    @Column(name = "industry_source_system", length = 20)
    private String industrySourceSystem;

    @Column(name = "internal_industry_code", length = 10)
    private String internalIndustryCode;

    @Column(name = "sbiz_scls_code", length = 6)
    private String sbizSclsCode;

    @Column(name = "employee_count")
    private Integer employeeCount;

    @Column(name = "source_system", nullable = false, length = 20)
    private String sourceSystem;

    @Column(name = "source_key", nullable = false, length = 64)
    private String sourceKey;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();

    protected EstablishmentEntity() {}

    public EstablishmentEntity(String sourceSystem, String sourceKey, String name) {
        this.sourceSystem = sourceSystem;
        this.sourceKey = sourceKey;
        this.name = name;
    }

    public Long getId() { return id; }
    public Long getBusinessId() { return businessId; }
    public String getBizNo() { return bizNo; }
    public String getName() { return name; }
    public String getAddressText() { return addressText; }
    public String getLegalCode() { return legalCode; }
    public BigDecimal getLatitude() { return latitude; }
    public BigDecimal getLongitude() { return longitude; }
    public String getSourceSystem() { return sourceSystem; }
    public String getSourceKey() { return sourceKey; }
    public String getInternalIndustryCode() { return internalIndustryCode; }
    public Integer getEmployeeCount() { return employeeCount; }

    public void setBusinessId(Long businessId) { this.businessId = businessId; }
    public void setBizNo(String bizNo) { this.bizNo = bizNo; }
    public void setName(String name) { this.name = name; }
    public void setBranchName(String branchName) { this.branchName = branchName; }
    public void setAddressText(String addressText) { this.addressText = addressText; }
    public void setPostalCode(String postalCode) { this.postalCode = postalCode; }
    public void setLegalCode(String legalCode) { this.legalCode = legalCode; }
    public void setLatitude(BigDecimal latitude) { this.latitude = latitude; }
    public void setLongitude(BigDecimal longitude) { this.longitude = longitude; }
    public void setGeocodeStatus(String geocodeStatus) { this.geocodeStatus = geocodeStatus; }
    public void setIndustrySourceCode(String industrySourceCode) { this.industrySourceCode = industrySourceCode; }
    public void setIndustrySourceSystem(String industrySourceSystem) { this.industrySourceSystem = industrySourceSystem; }
    public void setInternalIndustryCode(String internalIndustryCode) { this.internalIndustryCode = internalIndustryCode; }
    public void setSbizSclsCode(String sbizSclsCode) { this.sbizSclsCode = sbizSclsCode; }
    public void setEmployeeCount(Integer employeeCount) { this.employeeCount = employeeCount; }
}
