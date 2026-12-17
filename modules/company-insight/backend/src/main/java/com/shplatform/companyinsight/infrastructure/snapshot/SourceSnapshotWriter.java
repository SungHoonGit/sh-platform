package com.shplatform.companyinsight.infrastructure.snapshot;

import java.time.LocalDateTime;
import org.springframework.stereotype.Component;

/** source_snapshots 를 (source_code, snapshot_key) 기준으로 upsert 한다. */
@Component
public class SourceSnapshotWriter {

    private final SourceSnapshotRepository repository;

    public SourceSnapshotWriter(SourceSnapshotRepository repository) {
        this.repository = repository;
    }

    public void save(Long companyId, String sourceCode, String snapshotKey, String payloadJson) {
        SourceSnapshotEntity e = repository.findBySourceCodeAndSnapshotKey(sourceCode, snapshotKey)
                .orElseGet(() -> {
                    SourceSnapshotEntity n = new SourceSnapshotEntity();
                    n.setSourceCode(sourceCode);
                    n.setSnapshotKey(snapshotKey);
                    return n;
                });
        e.setCompanyId(companyId);
        e.setPayloadJson(payloadJson);
        e.setCollectedAt(LocalDateTime.now());
        repository.save(e);
    }
}
