package com.shplatform.companyinsight.infrastructure.geocode;

import org.springframework.data.jpa.repository.JpaRepository;

public interface PostalCodeCentroidRepository extends JpaRepository<PostalCodeCentroidEntity, String> {
}
