package com.example.shop.application.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProductSuggestionResponse {
    private Long id;
    private String name;
    private String slug;
    private BigDecimal minPrice;
    private String mainImageUrl;
    private String categoryName;
}
