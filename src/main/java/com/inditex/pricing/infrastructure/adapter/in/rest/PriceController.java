package com.inditex.pricing.infrastructure.adapter.in.rest;

import com.inditex.pricing.application.port.in.GetApplicablePriceUseCase;
import com.inditex.pricing.infrastructure.adapter.in.rest.api.PricesApi;
import com.inditex.pricing.infrastructure.adapter.in.rest.dto.PriceResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;

@RestController
class PriceController implements PricesApi {

    private final GetApplicablePriceUseCase getApplicablePriceUseCase;
    private final PriceRestMapper priceRestMapper;

    PriceController(GetApplicablePriceUseCase getApplicablePriceUseCase, PriceRestMapper priceRestMapper) {
        this.getApplicablePriceUseCase = getApplicablePriceUseCase;
        this.priceRestMapper = priceRestMapper;
    }

    @Override
    public ResponseEntity<PriceResponse> getApplicablePrice(LocalDateTime applicationDate, Long productId, Long brandId) {
        return ResponseEntity.ok(priceRestMapper.toResponse(
                getApplicablePriceUseCase.getApplicablePrice(applicationDate, productId, brandId)));
    }
}
