package com.example.productService.request;

import jakarta.validation.constraints.*;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ProductRequest {
        @NotBlank(message = "Name chahiye bhai")
        private String name;
        private String description;
        @NotNull
        @Positive(message = "Price 0 se bada hona chahiye")
        private Double price;
        @Min(0)
        private Integer stock;
        private String category;
}