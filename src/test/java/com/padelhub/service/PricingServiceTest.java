package com.padelhub.service;

import com.padelhub.TestData;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * PricingService only needs the pricing rules, so the tests create it with the real ones (no mocks needed).
 */
class PricingServiceTest {

    private final PricingService pricingService = TestData.pricingService();

    // ---------- court price: base price, then peak/off-peak rule, then plan discount ----------

    @Test
    void courtPrice_appliesThePlanDiscountAfterThePeakSurcharge() {
        BigDecimal price = pricingService.calculateCourtPrice(TestData.indoorCourt(), TestData.slot(1, 20, 0),
                TestData.premiumPlan());

        // 24.00 + 25% = 30.00, then 10% off = 27.00
        assertThat(price).isEqualByComparingTo("27.00");
    }

    // ---------- split ----------

    @Test
    void splitPayment_givesRemainderCentToFirstPlayer() {
        List<BigDecimal> shares = pricingService.splitTotal(new BigDecimal("10.00"), 3);

        assertThat(shares).containsExactly(new BigDecimal("3.34"), new BigDecimal("3.33"), new BigDecimal("3.33"));
    }
}
