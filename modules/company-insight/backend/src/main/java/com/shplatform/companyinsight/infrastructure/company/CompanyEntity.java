package com.shplatform.companyinsight.infrastructure.company;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "companies")
public class CompanyEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_key", nullable = false, length = 64)
    private String companyKey;

    @Column(name = "display_name", nullable = false, length = 255)
    private String displayName;

    @Column(name = "biz_no", length = 10)
    private String bizNo;

    @Column(name = "corp_reg_no", length = 13)
    private String corpRegNo;

    @Column(name = "dart_corp_code", length = 8)
    private String dartCorpCode;

    @Column(name = "representative_name", length = 100)
    private String representativeName;

    @Column(name = "company_status", length = 30)
    private String companyStatus;

    @Column(name = "founded_date")
    private LocalDate foundedDate;

    @Column(name = "employee_count")
    private Integer employeeCount;

    @Column(name = "industry_name", length = 200)
    private String industryName;

    @Column(name = "source_updated_at")
    private LocalDateTime sourceUpdatedAt;

    public Long getId() { return id; }
    public String getCompanyKey() { return companyKey; }
    public String getDisplayName() { return displayName; }
    public String getBizNo() { return bizNo; }
    public String getCorpRegNo() { return corpRegNo; }
    public String getDartCorpCode() { return dartCorpCode; }
    public String getRepresentativeName() { return representativeName; }
    public String getCompanyStatus() { return companyStatus; }
    public LocalDate getFoundedDate() { return foundedDate; }
    public Integer getEmployeeCount() { return employeeCount; }
    public String getIndustryName() { return industryName; }

    public void setCompanyKey(String companyKey) { this.companyKey = companyKey; }
    public void setDisplayName(String displayName) { this.displayName = displayName; }
    public void setBizNo(String bizNo) { this.bizNo = bizNo; }
    public void setCorpRegNo(String corpRegNo) { this.corpRegNo = corpRegNo; }
    public void setDartCorpCode(String dartCorpCode) { this.dartCorpCode = dartCorpCode; }
    public void setCompanyStatus(String companyStatus) { this.companyStatus = companyStatus; }
    public void setSourceUpdatedAt(LocalDateTime sourceUpdatedAt) { this.sourceUpdatedAt = sourceUpdatedAt; }
    public void setRepresentativeName(String representativeName) { this.representativeName = representativeName; }
    public void setFoundedDate(LocalDate foundedDate) { this.foundedDate = foundedDate; }
    public void setEmployeeCount(Integer employeeCount) { this.employeeCount = employeeCount; }
    public void setIndustryName(String industryName) { this.industryName = industryName; }
}
