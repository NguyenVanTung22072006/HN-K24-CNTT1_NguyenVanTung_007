package com.banking.models.entities;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "daily_limits", indexes = {
    // Chỉ mục tối ưu hóa cho truy vấn tìm kiếm hạn mức theo tài khoản ngân hàng
    @Index(name = "idx_daily_limits_bank_account_id", columnList = "bank_account_id")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DailyLimit {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Quan hệ 1-1 với BankAccount để quản lý hạn mức của mỗi tài khoản
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "bank_account_id", unique = true, nullable = false)
    private BankAccount bankAccount;

    @Column(name = "daily_limit_amount", nullable = false, precision = 19, scale = 4)
    @Builder.Default
    private BigDecimal dailyLimitAmount = new BigDecimal("50000000.0000"); // Hạn mức mặc định: 50,000,000 VND

    @Column(name = "used_amount", nullable = false, precision = 19, scale = 4)
    @Builder.Default
    private BigDecimal usedAmount = BigDecimal.ZERO;

    @Column(name = "last_updated_date", nullable = false)
    private LocalDate lastUpdatedDate;

    // Cơ chế khóa lạc quan (Optimistic Locking) chống Race Condition khi cập nhật đồng thời
    @Version
    @Column(name = "version")
    private Long version;

    @PrePersist
    protected void onCreate() {
        if (this.lastUpdatedDate == null) {
            this.lastUpdatedDate = LocalDate.now();
        }
    }
}
