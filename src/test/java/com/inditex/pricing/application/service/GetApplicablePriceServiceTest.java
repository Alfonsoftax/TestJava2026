package com.inditex.pricing.application.service;

import com.inditex.pricing.application.port.out.PriceRepositoryPort;
import com.inditex.pricing.domain.exception.PriceNotFoundException;
import com.inditex.pricing.domain.model.Price;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GetApplicablePriceServiceTest {

    private static final LocalDateTime APPLICATION_DATE = LocalDateTime.of(2020, 6, 14, 16, 0);
    private static final Long PRODUCT_ID = 35455L;
    private static final Long BRAND_ID = 1L;

    @Mock
    private PriceRepositoryPort priceRepositoryPort;

    @InjectMocks
    private GetApplicablePriceService service;

    @Test
    void shouldReturnHighestPrecedencePrice_whenSeveralCandidatesOverlap() {
        Price base = price(1, 0, LocalDateTime.of(2020, 6, 14, 0, 0), LocalDateTime.of(2020, 12, 31, 23, 59, 59), "35.50");
        Price promotion = price(2, 1, LocalDateTime.of(2020, 6, 14, 15, 0), LocalDateTime.of(2020, 6, 14, 18, 30), "25.45");
        when(priceRepositoryPort.findCandidates(APPLICATION_DATE, PRODUCT_ID, BRAND_ID)).thenReturn(List.of(base, promotion));

        Price result = service.getApplicablePrice(APPLICATION_DATE, PRODUCT_ID, BRAND_ID);

        assertThat(result).isEqualTo(promotion);
    }

    @Test
    void shouldReturnOnlyCandidate_whenThereIsOneCandidate() {
        Price base = price(1, 0, LocalDateTime.of(2020, 6, 14, 0, 0), LocalDateTime.of(2020, 12, 31, 23, 59, 59), "35.50");
        when(priceRepositoryPort.findCandidates(APPLICATION_DATE, PRODUCT_ID, BRAND_ID)).thenReturn(List.of(base));

        Price result = service.getApplicablePrice(APPLICATION_DATE, PRODUCT_ID, BRAND_ID);

        assertThat(result).isEqualTo(base);
    }

    @Test
    void shouldThrowPriceNotFound_whenThereAreNoCandidates() {
        LocalDateTime applicationDate = LocalDateTime.of(2019, 1, 1, 0, 0);
        when(priceRepositoryPort.findCandidates(applicationDate, PRODUCT_ID, BRAND_ID)).thenReturn(List.of());

        assertThatThrownBy(() -> service.getApplicablePrice(applicationDate, PRODUCT_ID, BRAND_ID))
                .isInstanceOf(PriceNotFoundException.class)
                .hasMessage("No applicable price for product 35455 and brand 1 at 2019-01-01T00:00");
    }

    private static Price price(int priceList, int priority, LocalDateTime startDate, LocalDateTime endDate, String amount) {
        return new Price(BRAND_ID, PRODUCT_ID, priceList, startDate, endDate, priority, new BigDecimal(amount), "EUR");
    }
}
