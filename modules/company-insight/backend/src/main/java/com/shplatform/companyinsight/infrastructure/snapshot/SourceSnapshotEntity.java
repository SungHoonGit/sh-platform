package com.shplatform.companyinsight.infrastructure.snapshot;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

@Entity
@Table(name = "source_snapshots")
public class SourceSnapshotEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "source_code", nullable = false, length = 50)
    private String sourceCode;

    @Column(name = "snapshot_key", length = 120)
    private String snapshotKey;

    @Column(name = "payload_json", columnDefinition = "json")
    private String payloadJson;

    @Column(name = "collected_at", nullable = false)
    private LocalDateTime collectedAt = LocalDateTime.now();

    public Long getId() { return id; }
    public Long getCompanyId() { return companyId; }
    public String getSourceCode() { return sourceCode; }
    public String getSnapshotKey() { return snapshotKey; }
    public String getPayloadJson() { return payloadJson; }
    public LocalDateTime getCollectedAt() { return collectedAt; }

    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public void setSourceCode(String sourceCode) { this.sourceCode = sourceCode; }
    public void setSnapshotKey(String snapshotKey) { this.snapshotKey = snapshotKey; }
    public void setPayloadJson(String payloadJson) { this.payloadJson = payloadJson; }
    public void setCollectedAt(LocalDateTime collectedAt) { this.collectedAt = collectedAt; }
}
