package com.shplatform.companyinsight.infrastructure.kcomwel;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

@Entity
@Table(name = "employment_insurance_status")
public class EmploymentInsuranceEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "biz_no", length = 10)
    private String bizNo;

    @Column(name = "insurance_type", nullable = false, length = 1)
    private String insuranceType;

    @Column(name = "workplace_name", length = 100)
    private String workplaceName;

    @Column(name = "permanent_count")
    private Integer permanentCount;

    @Column(name = "address_text", length = 200)
    private String addressText;

    @Column(name = "postal_code", length = 10)
    private String postalCode;

    @Column(name = "established_date", length = 8)
    private String establishedDate;

    @Column(name = "employment_industry_cd", length = 10)
    private String employmentIndustryCd;

    @Column(name = "employment_industry_nm", length = 100)
    private String employmentIndustryNm;

    @Column(name = "accident_industry_cd", length = 10)
    private String accidentIndustryCd;

    @Column(name = "accident_industry_nm", length = 100)
    private String accidentIndustryNm;

    @Column(name = "join_type", length = 1)
    private String joinType;

    @Column(name = "collected_at", nullable = false)
    private LocalDateTime collectedAt = LocalDateTime.now();

    public Long getId() { return id; }
    public Long getCompanyId() { return companyId; }
    public String getInsuranceType() { return insuranceType; }
    public String getWorkplaceName() { return workplaceName; }
    public Integer getPermanentCount() { return permanentCount; }
    public String getAddressText() { return addressText; }
    public String getEstablishedDate() { return establishedDate; }
    public String getJoinType() { return joinType; }

    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public void setBizNo(String bizNo) { this.bizNo = bizNo; }
    public void setInsuranceType(String insuranceType) { this.insuranceType = insuranceType; }
    public void setWorkplaceName(String workplaceName) { this.workplaceName = workplaceName; }
    public void setPermanentCount(Integer permanentCount) { this.permanentCount = permanentCount; }
    public void setAddressText(String addressText) { this.addressText = addressText; }
    public void setPostalCode(String postalCode) { this.postalCode = postalCode; }
    public void setEstablishedDate(String establishedDate) { this.establishedDate = establishedDate; }
    public void setEmploymentIndustryCd(String employmentIndustryCd) { this.employmentIndustryCd = employmentIndustryCd; }
    public void setEmploymentIndustryNm(String employmentIndustryNm) { this.employmentIndustryNm = employmentIndustryNm; }
    public void setAccidentIndustryCd(String accidentIndustryCd) { this.accidentIndustryCd = accidentIndustryCd; }
    public void setAccidentIndustryNm(String accidentIndustryNm) { this.accidentIndustryNm = accidentIndustryNm; }
    public void setJoinType(String joinType) { this.joinType = joinType; }
    public void setCollectedAt(LocalDateTime collectedAt) { this.collectedAt = collectedAt; }
}
