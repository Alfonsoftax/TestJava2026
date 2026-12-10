package com.inditex.pricing.infrastructure.adapter.out.persistence;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

import java.time.LocalDateTime;
import java.util.List;

interface SpringDataPriceRepository extends Repository<PriceEntity, Long> {

    @Query("""
           SELECT p FROM PriceEntity p
            WHERE p.brandId = :brandId
              AND p.productId = :productId
              AND :applicationDate BETWEEN p.startDate AND p.endDate
           """)
    List<PriceEntity> findCandidates(LocalDateTime applicationDate, Long productId, Long brandId);
}
