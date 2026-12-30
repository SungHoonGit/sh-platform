package com.shplatform.companyinsight.infrastructure.registry;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EstablishmentRepository extends JpaRepository<EstablishmentEntity, Long> {

    List<EstablishmentEntity> findBySourceSystemAndSourceKeyIn(String sourceSystem, Collection<String> sourceKeys);
}
