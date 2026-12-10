package com.inditex.pricing.infrastructure.adapter.out.persistence;

import com.inditex.pricing.domain.model.Price;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@Import(PricePersistenceAdapter.class)
class PricePersistenceAdapterTest {

    private static final Long PRODUCT_ID = 35455L;
    private static final Long BRAND_ID = 1L;

    @Autowired
    private PricePersistenceAdapter adapter;

    @Test
    void shouldReturnOverlappingPriceLists_whenDateIsCoveredBySeveralRanges() {
        List<Price> candidates = adapter.findCandidates(LocalDateTime.of(2020, 6, 14, 16, 0), PRODUCT_ID, BRAND_ID);

        assertThat(candidates).extracting(Price::priceList).containsExactlyInAnyOrder(1, 2);
    }

    @Test
    void shouldIncludePriceList_whenDateEqualsEndDate() {
        List<Price> candidates = adapter.findCandidates(LocalDateTime.of(2020, 6, 14, 18, 30, 0), PRODUCT_ID, BRAND_ID);

        assertThat(candidates).extracting(Price::priceList).contains(2);
    }

    @Test
    void shouldExcludePriceList_whenDateIsAfterEndDate() {
        List<Price> candidates = adapter.findCandidates(LocalDateTime.of(2020, 6, 14, 18, 30, 1), PRODUCT_ID, BRAND_ID);

        assertThat(candidates).extracting(Price::priceList).doesNotContain(2);
    }

    @Test
    void shouldReturnEmptyList_whenProductDoesNotExist() {
        List<Price> candidates = adapter.findCandidates(LocalDateTime.of(2020, 6, 14, 10, 0), 99999L, BRAND_ID);

        assertThat(candidates).isEmpty();
    }

    @Test
    void shouldMapAllColumnsToDomain_whenPriceIsFound() {
        List<Price> candidates = adapter.findCandidates(LocalDateTime.of(2020, 6, 15, 10, 0), PRODUCT_ID, BRAND_ID);

        Price priceList3 = candidates.stream().filter(price -> price.priceList() == 3).findFirst().orElseThrow();
        assertThat(priceList3).isEqualTo(new Price(BRAND_ID, PRODUCT_ID, 3,
                LocalDateTime.of(2020, 6, 15, 0, 0), LocalDateTime.of(2020, 6, 15, 11, 0),
                1, new BigDecimal("30.50"), "EUR"));
        assertThat(priceList3.amount().scale()).isEqualTo(2);
    }
}
