package com.inditex.pricing.domain.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Comparator;

public record Price(
        Long brandId,
        Long productId,
        Integer priceList,
        LocalDateTime startDate,
        LocalDateTime endDate,
        Integer priority,
        BigDecimal amount,
        String currency) {

    public static final Comparator<Price> PRECEDENCE =
            Comparator.comparing(Price::priority)
                      .thenComparing(Price::startDate);
}
