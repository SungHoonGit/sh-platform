package com.shplatform.companyinsight.infrastructure.registry;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BusinessRepository extends JpaRepository<BusinessEntity, Long> {

    Optional<BusinessEntity> findByBizNo(String bizNo);

    List<BusinessEntity> findByBizNoIn(Collection<String> bizNos);
}
