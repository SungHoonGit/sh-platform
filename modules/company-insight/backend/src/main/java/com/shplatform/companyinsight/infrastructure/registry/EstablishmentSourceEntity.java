package com.shplatform.companyinsight.infrastructure.registry;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

@Entity
@Table(name = "establishment_sources")
public class EstablishmentSourceEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "establishment_id", nullable = false)
    private Long establishmentId;

    @Column(name = "source_system", nullable = false, length = 20)
    private String sourceSystem;

    @Column(name = "source_key", nullable = false, length = 64)
    private String sourceKey;

    @Column(name = "collected_at", nullable = false)
    private LocalDateTime collectedAt = LocalDateTime.now();

    protected EstablishmentSourceEntity() {}

    public EstablishmentSourceEntity(Long establishmentId, String sourceSystem, String sourceKey) {
        this.establishmentId = establishmentId;
        this.sourceSystem = sourceSystem;
        this.sourceKey = sourceKey;
    }

    public Long getEstablishmentId() { return establishmentId; }
    public String getSourceSystem() { return sourceSystem; }
    public String getSourceKey() { return sourceKey; }
}
