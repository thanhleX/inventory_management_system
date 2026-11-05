package com.example.shop.application.dto.response;

import java.math.BigDecimal;

public interface PriceRangeProjection {
    BigDecimal getMinPrice();
    BigDecimal getMaxPrice();
}
