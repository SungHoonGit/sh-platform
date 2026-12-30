package com.shplatform.companyinsight.infrastructure.registry;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EstablishmentSourceRepository extends JpaRepository<EstablishmentSourceEntity, Long> {

    List<EstablishmentSourceEntity> findBySourceSystemAndSourceKeyIn(String sourceSystem, Collection<String> sourceKeys);
}
