package com.banking.models.dto;

import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DailyLimitResponse {
    private String accountNumber;
    private BigDecimal dailyLimitAmount;
    private BigDecimal usedAmount;
    private LocalDate lastUpdatedDate;
}
