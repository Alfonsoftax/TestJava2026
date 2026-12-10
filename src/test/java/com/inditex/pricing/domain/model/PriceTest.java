package com.inditex.pricing.domain.model;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

class PriceTest {

    @Test
    void shouldPreferHighestPriority_whenCandidatesOverlap() {
        Price base = price(1, 0, LocalDateTime.of(2020, 6, 14, 0, 0));
        Price promotion = price(2, 1, LocalDateTime.of(2020, 6, 14, 15, 0));

        Price winner = Stream.of(promotion, base).max(Price.PRECEDENCE).orElseThrow();

        assertThat(winner).isEqualTo(promotion);
    }

    @Test
    void shouldPreferMostRecentStartDate_whenPrioritiesAreTied() {
        Price older = price(3, 1, LocalDateTime.of(2020, 6, 15, 0, 0));
        Price newer = price(4, 1, LocalDateTime.of(2020, 6, 15, 16, 0));

        Price winner = Stream.of(newer, older).max(Price.PRECEDENCE).orElseThrow();

        assertThat(winner).isEqualTo(newer);
    }

    private static Price price(int priceList, int priority, LocalDateTime startDate) {
        return new Price(1L, 35455L, priceList, startDate, LocalDateTime.of(2020, 12, 31, 23, 59, 59),
                priority, new BigDecimal("35.50"), "EUR");
    }
}
