package com.shplatform.companyinsight.infrastructure.company;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CompanyRepository extends JpaRepository<CompanyEntity, Long> {
    List<CompanyEntity> findByDisplayNameContainingIgnoreCaseOrderByDisplayNameAsc(String q, Pageable pageable);
    Optional<CompanyEntity> findFirstByBizNo(String bizNo);
}
