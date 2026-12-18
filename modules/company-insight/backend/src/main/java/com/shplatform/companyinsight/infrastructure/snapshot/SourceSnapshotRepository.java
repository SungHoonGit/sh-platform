package com.shplatform.companyinsight.infrastructure.snapshot;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface SourceSnapshotRepository extends JpaRepository<SourceSnapshotEntity, Long> {
    Optional<SourceSnapshotEntity> findBySourceCodeAndSnapshotKey(String sourceCode, String snapshotKey);
    List<SourceSnapshotEntity> findByCompanyIdAndSourceCodeOrderByCollectedAtDesc(Long companyId, String sourceCode);

    @Query("SELECT s.sourceCode, COUNT(s) FROM SourceSnapshotEntity s GROUP BY s.sourceCode")
    List<Object[]> countGroupBySourceCode();
}
