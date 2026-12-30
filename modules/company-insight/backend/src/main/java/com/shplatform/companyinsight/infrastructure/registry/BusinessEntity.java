package com.shplatform.companyinsight.infrastructure.registry;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "businesses")
public class BusinessEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "biz_no", length = 10, unique = true)
    private String bizNo;

    @Column(name = "display_name", nullable = false, length = 255)
    private String displayName;

    @Column(name = "representative_name", length = 100)
    private String representativeName;

    @Column(name = "corp_reg_no", length = 13)
    private String corpRegNo;

    @Column(name = "dart_corp_code", length = 8)
    private String dartCorpCode;

    @Column(name = "founded_date")
    private LocalDate foundedDate;

    @Column(name = "business_status", length = 20)
    private String businessStatus;

    @Column(name = "tax_type", length = 100)
    private String taxType;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();

    protected BusinessEntity() {}

    public BusinessEntity(String bizNo, String displayName) {
        this.bizNo = bizNo;
        this.displayName = displayName;
    }

    public Long getId() { return id; }
    public String getBizNo() { return bizNo; }
    public String getDisplayName() { return displayName; }
    public String getRepresentativeName() { return representativeName; }
    public String getCorpRegNo() { return corpRegNo; }
    public LocalDate getFoundedDate() { return foundedDate; }
    public String getBusinessStatus() { return businessStatus; }

    public void setDisplayName(String displayName) { this.displayName = displayName; }
    public void setRepresentativeName(String representativeName) { this.representativeName = representativeName; }
    public void setCorpRegNo(String corpRegNo) { this.corpRegNo = corpRegNo; }
    public void setDartCorpCode(String dartCorpCode) { this.dartCorpCode = dartCorpCode; }
    public void setFoundedDate(LocalDate foundedDate) { this.foundedDate = foundedDate; }
    public void setBusinessStatus(String businessStatus) { this.businessStatus = businessStatus; }
    public void setTaxType(String taxType) { this.taxType = taxType; }
}
