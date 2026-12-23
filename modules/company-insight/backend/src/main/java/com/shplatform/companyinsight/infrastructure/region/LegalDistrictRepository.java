package com.shplatform.companyinsight.infrastructure.region;

import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LegalDistrictRepository extends JpaRepository<LegalDistrictEntity, String> {

    List<LegalDistrictEntity> findByLocataddNmContainingIgnoreCaseOrderByRegionCdAsc(String q, Pageable pageable);
}
