package com.shplatform.companyinsight.infrastructure.ingestion;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

@Entity
@Table(name = "ingestion_runs")
public class IngestionRunEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "source_code", nullable = false, length = 50)
    private String sourceCode;

    @Column(name = "run_type", nullable = false, length = 30)
    private String runType;

    @Column(name = "status", nullable = false, length = 20)
    private String status;

    @Column(name = "started_at", nullable = false)
    private LocalDateTime startedAt;

    @Column(name = "ended_at")
    private LocalDateTime endedAt;

    @Column(name = "total_count")
    private Integer totalCount;

    @Column(name = "success_count")
    private Integer successCount;

    @Column(name = "fail_count")
    private Integer failCount;

    @Column(name = "message", length = 1000)
    private String message;

    public Long getId() { return id; }
    public String getSourceCode() { return sourceCode; }
    public String getRunType() { return runType; }
    public String getStatus() { return status; }
    public LocalDateTime getStartedAt() { return startedAt; }
    public LocalDateTime getEndedAt() { return endedAt; }
    public Integer getTotalCount() { return totalCount; }
    public Integer getSuccessCount() { return successCount; }
    public Integer getFailCount() { return failCount; }
    public String getMessage() { return message; }

    public void setSourceCode(String sourceCode) { this.sourceCode = sourceCode; }
    public void setRunType(String runType) { this.runType = runType; }
    public void setStatus(String status) { this.status = status; }
    public void setStartedAt(LocalDateTime startedAt) { this.startedAt = startedAt; }
    public void setEndedAt(LocalDateTime endedAt) { this.endedAt = endedAt; }
    public void setTotalCount(Integer totalCount) { this.totalCount = totalCount; }
    public void setSuccessCount(Integer successCount) { this.successCount = successCount; }
    public void setFailCount(Integer failCount) { this.failCount = failCount; }
    public void setMessage(String message) { this.message = message; }
}
