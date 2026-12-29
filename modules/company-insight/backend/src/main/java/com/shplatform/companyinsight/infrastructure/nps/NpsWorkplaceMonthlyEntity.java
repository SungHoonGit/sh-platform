package com.shplatform.companyinsight.infrastructure.nps;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

@Entity
@Table(name = "nps_workplace_monthly")
public class NpsWorkplaceMonthlyEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "biz_no", length = 10)
    private String bizNo;

    @Column(name = "workplace_name", nullable = false, length = 255)
    private String workplaceName;

    @Column(name = "workplace_name_norm", nullable = false, length = 255)
    private String workplaceNameNorm;

    @Column(name = "address_text", length = 500)
    private String addressText;

    @Column(name = "postal_code", length = 10)
    private String postalCode;

    @Column(name = "legal_code", length = 10)
    private String legalCode;

    @Column(name = "employee_count")
    private Integer employeeCount;

    @Column(name = "subscriber_count")
    private Integer subscriberCount;

    @Column(name = "monthly_charge")
    private Long monthlyCharge;

    @Column(name = "new_join_count")
    private Integer newJoinCount;

    @Column(name = "lost_join_count")
    private Integer lostJoinCount;

    @Column(name = "reference_yyyymm", nullable = false, length = 6)
    private String referenceYyyymm;

    @Column(name = "source_file_name", length = 255)
    private String sourceFileName;

    @Column(name = "collected_at", nullable = false)
    private LocalDateTime collectedAt = LocalDateTime.now();

    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public void setBizNo(String bizNo) { this.bizNo = bizNo; }
    public void setWorkplaceName(String workplaceName) { this.workplaceName = workplaceName; }
    public void setWorkplaceNameNorm(String workplaceNameNorm) { this.workplaceNameNorm = workplaceNameNorm; }
    public void setAddressText(String addressText) { this.addressText = addressText; }
    public void setPostalCode(String postalCode) { this.postalCode = postalCode; }
    public void setLegalCode(String legalCode) { this.legalCode = legalCode; }
    public void setEmployeeCount(Integer employeeCount) { this.employeeCount = employeeCount; }
    public void setSubscriberCount(Integer subscriberCount) { this.subscriberCount = subscriberCount; }
    public void setMonthlyCharge(Long monthlyCharge) { this.monthlyCharge = monthlyCharge; }
    public void setNewJoinCount(Integer newJoinCount) { this.newJoinCount = newJoinCount; }
    public void setLostJoinCount(Integer lostJoinCount) { this.lostJoinCount = lostJoinCount; }
    public void setReferenceYyyymm(String referenceYyyymm) { this.referenceYyyymm = referenceYyyymm; }
    public void setSourceFileName(String sourceFileName) { this.sourceFileName = sourceFileName; }

    public Long getCompanyId() { return companyId; }
    public String getWorkplaceName() { return workplaceName; }
    public String getAddressText() { return addressText; }
    public String getPostalCode() { return postalCode; }
    public String getLegalCode() { return legalCode; }
    public String getReferenceYyyymm() { return referenceYyyymm; }
    public Integer getEmployeeCount() { return employeeCount; }
    public Integer getSubscriberCount() { return subscriberCount; }
    public Long getMonthlyCharge() { return monthlyCharge; }
    public Integer getNewJoinCount() { return newJoinCount; }
    public Integer getLostJoinCount() { return lostJoinCount; }
}
