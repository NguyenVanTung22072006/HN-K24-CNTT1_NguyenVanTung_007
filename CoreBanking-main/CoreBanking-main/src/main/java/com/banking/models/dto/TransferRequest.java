package com.banking.models.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TransferRequest {

    @NotBlank(message = "Số tài khoản nguồn không được để trống")
    private String sourceAccountNumber;

    @NotBlank(message = "Số tài khoản đích không được để trống")
    private String destinationAccountNumber;

    @NotNull(message = "Số tiền giao dịch không được để trống")
    @DecimalMin(value = "0.01", message = "Số tiền giao dịch tối thiểu phải lớn hơn hoặc bằng 0.01")
    private BigDecimal amount;

    @Size(max = 255, message = "Nội dung chuyển khoản tối đa 255 ký tự")
    private String description;
}
