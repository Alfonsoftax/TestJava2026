package com.inditex.pricing.application.port.out;

import com.inditex.pricing.domain.model.Price;

import java.time.LocalDateTime;
import java.util.List;

public interface PriceRepositoryPort {

    List<Price> findCandidates(LocalDateTime applicationDate, Long productId, Long brandId);
}
