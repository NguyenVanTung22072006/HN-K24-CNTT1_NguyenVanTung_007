package com.banking.models.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UpdateDailyLimitRequest {

    @NotNull(message = "Hạn mức ngày không được để trống")
    @DecimalMin(value = "0.00", message = "Hạn mức ngày tối thiểu phải lớn hơn hoặc bằng 0")
    private BigDecimal dailyLimitAmount;
}
