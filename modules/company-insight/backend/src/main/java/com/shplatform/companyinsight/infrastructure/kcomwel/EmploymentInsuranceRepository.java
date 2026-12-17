package com.shplatform.companyinsight.infrastructure.kcomwel;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EmploymentInsuranceRepository extends JpaRepository<EmploymentInsuranceEntity, Long> {
    Optional<EmploymentInsuranceEntity> findByCompanyIdAndInsuranceType(Long companyId, String insuranceType);

    List<EmploymentInsuranceEntity> findByCompanyIdOrderByInsuranceTypeAsc(Long companyId);
}
