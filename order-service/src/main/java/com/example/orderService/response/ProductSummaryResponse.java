package com.example.orderService.response;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Projection of product-service response returned from stock reserve and release endpoints.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class ProductSummaryResponse {

    private Long id;
    private String name;
    private Double price;
    private Integer stock;
    private String category;
}
