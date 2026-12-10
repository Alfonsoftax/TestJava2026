package com.inditex.pricing.domain.exception;

import java.time.LocalDateTime;

public class PriceNotFoundException extends RuntimeException {

    public PriceNotFoundException(LocalDateTime applicationDate, Long productId, Long brandId) {
        super("No applicable price for product %d and brand %d at %s"
                .formatted(productId, brandId, applicationDate));
    }
}
