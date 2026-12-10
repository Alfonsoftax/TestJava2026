package com.inditex.pricing.infrastructure.adapter.out.persistence;

import com.inditex.pricing.application.port.out.PriceRepositoryPort;
import com.inditex.pricing.domain.model.Price;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

@Component
class PricePersistenceAdapter implements PriceRepositoryPort {

    private final SpringDataPriceRepository repository;

    PricePersistenceAdapter(SpringDataPriceRepository repository) {
        this.repository = repository;
    }

    @Override
    public List<Price> findCandidates(LocalDateTime applicationDate, Long productId, Long brandId) {
        return repository.findCandidates(applicationDate, productId, brandId).stream()
                .map(PriceEntity::toDomain)
                .toList();
    }
}
