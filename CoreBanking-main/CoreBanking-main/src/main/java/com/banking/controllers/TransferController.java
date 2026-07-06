package com.banking.controllers;

import com.banking.advice.ApiResponse;
import com.banking.models.dto.DailyLimitResponse;
import com.banking.models.dto.TransferRequest;
import com.banking.models.dto.TransferResponse;
import com.banking.models.dto.UpdateDailyLimitRequest;
import com.banking.models.entities.DailyLimit;
import com.banking.models.entities.TransactionHistory;
import com.banking.models.services.TransferService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class TransferController {

    private final TransferService transferService;

    /**
     * 1. POST /api/transfers - Thực hiện chuyển khoản (có kiểm soát hạn mức daily limit).
     *
     * @param request   Dữ liệu yêu cầu chuyển tiền từ client
     * @param principal Thông tin tài khoản đăng nhập (Spring Security principal)
     * @return Thông tin kết quả giao dịch thành công đóng gói trong ApiResponse
     */
    @PostMapping("/transfers")
    public ResponseEntity<ApiResponse<TransferResponse>> transfer(
            @Valid @RequestBody TransferRequest request,
            Principal principal) {

        String ownerEmail = principal.getName(); // Trích xuất email từ JWT token của người dùng đăng nhập

        TransactionHistory tx = transferService.transferMoney(
                request.getSourceAccountNumber(),
                request.getDestinationAccountNumber(),
                request.getAmount(),
                request.getDescription(),
                ownerEmail
        );

        TransferResponse response = TransferResponse.builder()
                .transactionCode(tx.getTransactionCode())
                .sourceAccountNumber(tx.getSourceAccount().getAccountNumber())
                .destinationAccountNumber(tx.getDestinationAccount().getAccountNumber())
                .amount(tx.getAmount())
                .status(tx.getStatus().name())
                .description(tx.getDescription())
                .createdAt(tx.getCreatedAt())
                .build();

        return ResponseEntity.ok(ApiResponse.success(response, "Giao dịch chuyển tiền thực hiện thành công"));
    }

    /**
     * 2. PUT /api/accounts/{accountId}/daily-limit - Cập nhật Daily Limit của tài khoản.
     * Ở đây, {accountId} đóng vai trò là số tài khoản (accountNumber) để định danh.
     *
     * @param accountNumber Số tài khoản cần cập nhật hạn mức
     * @param request       Hạn mức mới mong muốn thiết lập
     * @param principal     Thông tin tài khoản đăng nhập (Spring Security principal)
     * @return Thông tin hạn mức sau khi cập nhật đóng gói trong ApiResponse
     */
    @PutMapping("/accounts/{accountId}/daily-limit")
    public ResponseEntity<ApiResponse<DailyLimitResponse>> updateDailyLimit(
            @PathVariable("accountId") String accountNumber,
            @Valid @RequestBody UpdateDailyLimitRequest request,
            Principal principal) {

        String ownerEmail = principal.getName(); // Trích xuất email từ JWT token của người dùng đăng nhập

        DailyLimit limit = transferService.updateDailyLimit(
                accountNumber,
                request.getDailyLimitAmount(),
                ownerEmail
        );

        DailyLimitResponse response = DailyLimitResponse.builder()
                .accountNumber(limit.getBankAccount().getAccountNumber())
                .dailyLimitAmount(limit.getDailyLimitAmount())
                .usedAmount(limit.getUsedAmount())
                .lastUpdatedDate(limit.getLastUpdatedDate())
                .build();

        return ResponseEntity.ok(ApiResponse.success(response, "Cập nhật hạn mức chuyển tiền hàng ngày thành công"));
    }
}
