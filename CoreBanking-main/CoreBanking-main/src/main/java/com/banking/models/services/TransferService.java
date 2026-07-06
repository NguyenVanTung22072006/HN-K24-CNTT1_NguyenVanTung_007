package com.banking.models.services;

import com.banking.exceptions.BusinessException;
import com.banking.exceptions.DailyLimitExceededException;
import com.banking.models.entities.BankAccount;
import com.banking.models.entities.DailyLimit;
import com.banking.models.entities.TransactionHistory;
import com.banking.models.repositories.BankAccountRepository;
import com.banking.models.repositories.DailyLimitRepository;
import com.banking.models.repositories.TransactionHistoryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class TransferService {

    private final BankAccountRepository bankAccountRepository;
    private final DailyLimitRepository dailyLimitRepository;
    private final TransactionHistoryRepository transactionHistoryRepository;

    /**
     * Thực hiện chuyển tiền giữa 2 tài khoản và kiểm soát hạn mức giao dịch hàng ngày.
     *
     * @param sourceAccountNumber      Số tài khoản nguồn
     * @param destinationAccountNumber Số tài khoản đích
     * @param amount                   Số tiền chuyển khoản
     * @param description              Nội dung chuyển khoản
     * @param ownerEmail               Email chủ tài khoản nguồn (người dùng đang đăng nhập)
     * @return Thông tin giao dịch thành công
     */
    @Transactional
    public TransactionHistory transferMoney(String sourceAccountNumber, String destinationAccountNumber, BigDecimal amount, String description, String ownerEmail) {
        // 1. Kiểm tra đầu vào hợp lệ
        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException(400, "Số tiền chuyển khoản phải lớn hơn 0");
        }
        if (sourceAccountNumber.equals(destinationAccountNumber)) {
            throw new BusinessException(400, "Tài khoản nguồn và tài khoản đích không được trùng nhau");
        }

        // 2. Khóa ghi tài khoản nguồn và đích sử dụng Pessimistic Lock tránh Race Condition số dư
        BankAccount sourceAccount = bankAccountRepository.findByAccountNumberWithLock(sourceAccountNumber)
                .orElseThrow(() -> new BusinessException(404, "Tài khoản nguồn không tồn tại"));

        BankAccount destinationAccount = bankAccountRepository.findByAccountNumberWithLock(destinationAccountNumber)
                .orElseThrow(() -> new BusinessException(404, "Tài khoản đích không tồn tại"));

        // 3. Kiểm tra bảo mật: Chỉ chủ tài khoản nguồn được phép chuyển khoản đi
        if (!sourceAccount.getCustomer().getEmail().equals(ownerEmail)) {
            throw new BusinessException(403, "Bạn không có quyền chuyển tiền từ tài khoản này");
        }

        // 4. Kiểm tra trạng thái tài khoản
        if (sourceAccount.getStatus() != BankAccount.AccountStatus.ACTIVE) {
            throw new BusinessException(400, "Tài khoản nguồn đang không hoạt động");
        }
        if (destinationAccount.getStatus() != BankAccount.AccountStatus.ACTIVE) {
            throw new BusinessException(400, "Tài khoản đích đang không hoạt động");
        }

        // 5. Kiểm tra số dư tài khoản nguồn
        if (sourceAccount.getBalance().compareTo(amount) < 0) {
            throw new BusinessException(400, "Số dư tài khoản không đủ để thực hiện giao dịch");
        }

        // 6. Lấy thông tin cấu hình hạn mức DailyLimit của tài khoản nguồn
        DailyLimit dailyLimit = dailyLimitRepository.findByBankAccount(sourceAccount)
                .orElseGet(() -> {
                    // Nếu chưa cấu hình hạn mức riêng, khởi tạo hạn mức mặc định
                    DailyLimit newLimit = DailyLimit.builder()
                            .bankAccount(sourceAccount)
                            .dailyLimitAmount(new BigDecimal("50000000.0000")) // Mặc định 50 triệu VND
                            .usedAmount(BigDecimal.ZERO)
                            .lastUpdatedDate(LocalDate.now())
                            .build();
                    return dailyLimitRepository.save(newLimit);
                });

        // 7. Tính tổng tiền đã chuyển khoản thành công hôm nay từ bảng TransactionHistory
        LocalDateTime startOfDay = LocalDate.now().atStartOfDay();
        BigDecimal totalSpentToday = transactionHistoryRepository.sumTransferAmountToday(sourceAccount.getId(), startOfDay);

        // 8. So sánh tổng số tiền chuyển (gồm giao dịch mới) với hạn mức cho phép
        BigDecimal totalWithNewAmount = totalSpentToday.add(amount);
        if (totalWithNewAmount.compareTo(dailyLimit.getDailyLimitAmount()) > 0) {
            throw new DailyLimitExceededException(
                String.format("Giao dịch thất bại do vượt quá hạn mức chuyển tiền ngày. Hạn mức còn lại: %s VND",
                        dailyLimit.getDailyLimitAmount().subtract(totalSpentToday).max(BigDecimal.ZERO).toPlainString())
            );
        }

        // 9. Trừ tiền tài khoản nguồn và cộng tiền tài khoản đích
        sourceAccount.setBalance(sourceAccount.getBalance().subtract(amount));
        destinationAccount.setBalance(destinationAccount.getBalance().add(amount));
        bankAccountRepository.save(sourceAccount);
        bankAccountRepository.save(destinationAccount);

        // 10. Cập nhật trạng thái hạn mức đã dùng trong ngày của thực thể DailyLimit
        dailyLimit.setUsedAmount(totalWithNewAmount);
        dailyLimit.setLastUpdatedDate(LocalDate.now());
        dailyLimitRepository.save(dailyLimit);

        // 11. Ghi nhận lịch sử giao dịch thành công
        String transactionCode = "TX" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase();
        TransactionHistory transaction = TransactionHistory.builder()
                .transactionCode(transactionCode)
                .sourceAccount(sourceAccount)
                .destinationAccount(destinationAccount)
                .amount(amount)
                .type(TransactionHistory.TransactionType.TRANSFER)
                .status(TransactionHistory.TransactionStatus.SUCCESS)
                .description(description)
                .build();

        return transactionHistoryRepository.save(transaction);
    }

    /**
     * Cập nhật cấu hình hạn mức giao dịch trong ngày (Daily Limit) cho tài khoản ngân hàng.
     * Chỉ cho phép chủ sở hữu tài khoản thực hiện.
     *
     * @param accountNumber    Số tài khoản ngân hàng
     * @param dailyLimitAmount Số tiền hạn mức ngày mới
     * @param ownerEmail       Email của người dùng hiện tại đang đăng nhập
     * @return Thông tin hạn mức sau khi cập nhật
     */
    @Transactional
    public DailyLimit updateDailyLimit(String accountNumber, BigDecimal dailyLimitAmount, String ownerEmail) {
        if (dailyLimitAmount.compareTo(BigDecimal.ZERO) < 0) {
            throw new BusinessException(400, "Hạn mức ngày không được phép nhỏ hơn 0");
        }

        BankAccount bankAccount = bankAccountRepository.findByAccountNumber(accountNumber)
                .orElseThrow(() -> new BusinessException(404, "Tài khoản ngân hàng không tồn tại"));

        // Kiểm tra bảo mật: Chỉ chủ tài khoản được thực hiện
        if (!bankAccount.getCustomer().getEmail().equals(ownerEmail)) {
            throw new BusinessException(403, "Bạn không có quyền thay đổi hạn mức của tài khoản này");
        }

        DailyLimit dailyLimit = dailyLimitRepository.findByBankAccount(bankAccount)
                .orElseGet(() -> DailyLimit.builder()
                        .bankAccount(bankAccount)
                        .dailyLimitAmount(dailyLimitAmount)
                        .usedAmount(BigDecimal.ZERO)
                        .lastUpdatedDate(LocalDate.now())
                        .build());

        dailyLimit.setDailyLimitAmount(dailyLimitAmount);
        return dailyLimitRepository.save(dailyLimit);
    }
}
