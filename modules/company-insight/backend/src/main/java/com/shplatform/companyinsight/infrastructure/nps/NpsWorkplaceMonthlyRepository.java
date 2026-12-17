package com.shplatform.companyinsight.infrastructure.nps;

import org.springframework.data.jpa.repository.JpaRepository;

public interface NpsWorkplaceMonthlyRepository extends JpaRepository<NpsWorkplaceMonthlyEntity, Long> {
    boolean existsByBizNoAndReferenceYyyymmAndWorkplaceNameNorm(String bizNo, String referenceYyyymm, String workplaceNameNorm);
}
