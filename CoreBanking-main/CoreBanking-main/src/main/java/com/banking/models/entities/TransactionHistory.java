package com.banking.models.entities;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "transaction_histories", indexes = {
    // Chỉ mục tối ưu hóa cho truy vấn JPQL tính tổng số tiền chuyển trong ngày
    @Index(name = "idx_source_account_created_status_type", columnList = "source_account_id, created_at, status, type")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@NamedQuery(
    name = "TransactionHistory.sumTransferAmountToday",
    query = "SELECT COALESCE(SUM(t.amount), 0) FROM TransactionHistory t " +
            "WHERE t.sourceAccount.id = :accountId " +
            "AND t.createdAt >= :startOfDay " +
            "AND t.status = com.banking.models.entities.TransactionHistory.TransactionStatus.SUCCESS " +
            "AND t.type = com.banking.models.entities.TransactionHistory.TransactionType.TRANSFER"
)
public class TransactionHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "transaction_code", unique = true, nullable = false, length = 50)
    private String transactionCode;

    // Sử dụng FetchType.LAZY để tránh load thừa thông tin tài khoản nguồn khi không cần thiết
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "source_account_id", nullable = false)
    private BankAccount sourceAccount;

    // Sử dụng FetchType.LAZY tương tự cho tài khoản đích
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "destination_account_id", nullable = false)
    private BankAccount destinationAccount;

    @Column(name = "amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal amount;

    @Column(name = "currency", nullable = false, length = 10)
    @Builder.Default
    private String currency = "VND";

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 20)
    private TransactionType type; // TRANSFER, DEPOSIT, WITHDRAWAL

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private TransactionStatus status; // SUCCESS, FAILED, PENDING

    @Column(name = "description", length = 255)
    private String description;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }

    public enum TransactionType {
        TRANSFER, DEPOSIT, WITHDRAWAL
    }

    public enum TransactionStatus {
        SUCCESS, FAILED, PENDING
    }
}
