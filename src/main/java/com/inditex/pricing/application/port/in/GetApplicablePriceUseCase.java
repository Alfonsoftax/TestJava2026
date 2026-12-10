package com.inditex.pricing.application.port.in;

import com.inditex.pricing.domain.model.Price;

import java.time.LocalDateTime;

public interface GetApplicablePriceUseCase {

    Price getApplicablePrice(LocalDateTime applicationDate, Long productId, Long brandId);
}
