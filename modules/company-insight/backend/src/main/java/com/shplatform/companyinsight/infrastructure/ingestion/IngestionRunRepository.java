package com.shplatform.companyinsight.infrastructure.ingestion;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface IngestionRunRepository extends JpaRepository<IngestionRunEntity, Long> {

    @Query("""
            SELECT r FROM IngestionRunEntity r
            WHERE (:source = '' OR r.sourceCode = :source)
              AND (:status = '' OR r.status = :status)
              AND (:q = ''
                   OR LOWER(r.sourceCode) LIKE LOWER(CONCAT('%', :q, '%'))
                   OR LOWER(COALESCE(r.message, '')) LIKE LOWER(CONCAT('%', :q, '%')))
            ORDER BY r.startedAt DESC, r.id DESC
            """)
    Page<IngestionRunEntity> search(@Param("source") String source, @Param("status") String status,
            @Param("q") String q, Pageable pageable);

    List<IngestionRunEntity> findTop20ByOrderByStartedAtDescIdDesc();

    Optional<IngestionRunEntity> findFirstBySourceCodeAndRunTypeOrderByStartedAtDescIdDesc(
            String sourceCode, String runType);
}
