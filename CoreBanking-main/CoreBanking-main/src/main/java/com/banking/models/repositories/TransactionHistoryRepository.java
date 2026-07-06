package com.banking.models.repositories;

import com.banking.models.entities.TransactionHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface TransactionHistoryRepository extends JpaRepository<TransactionHistory, Long> {

    /**
     * 1. Tìm tất cả giao dịch chuyển tiền (TRANSFER) của một tài khoản nguồn phát sinh trong ngày hôm nay.
     *
     * @param accountId   ID của tài khoản nguồn
     * @param startOfDay  Thời điểm bắt đầu ngày (thường là 00:00:00)
     * @return Danh sách các giao dịch TransactionHistory thỏa mãn
     */
    @Query("SELECT t FROM TransactionHistory t " +
           "WHERE t.sourceAccount.id = :accountId " +
           "AND t.createdAt >= :startOfDay " +
           "AND t.type = com.banking.models.entities.TransactionHistory.TransactionType.TRANSFER")
    List<TransactionHistory> findTransfersToday(
            @Param("accountId") Long accountId,
            @Param("startOfDay") LocalDateTime startOfDay);

    /**
     * 2. Tính tổng số tiền đã chuyển khoản thành công (SUCCESS) trong ngày của một tài khoản.
     * Sử dụng COALESCE để trả về BigDecimal.ZERO nếu hôm nay tài khoản chưa phát sinh giao dịch nào.
     *
     * @param accountId   ID của tài khoản nguồn
     * @param startOfDay  Thời điểm bắt đầu ngày (thường là 00:00:00)
     * @return Tổng số tiền đã chuyển dưới dạng BigDecimal
     */
    @Query("SELECT COALESCE(SUM(t.amount), 0) FROM TransactionHistory t " +
           "WHERE t.sourceAccount.id = :accountId " +
           "AND t.createdAt >= :startOfDay " +
           "AND t.status = com.banking.models.entities.TransactionHistory.TransactionStatus.SUCCESS " +
           "AND t.type = com.banking.models.entities.TransactionHistory.TransactionType.TRANSFER")
    BigDecimal sumTransferAmountToday(
            @Param("accountId") Long accountId,
            @Param("startOfDay") LocalDateTime startOfDay);
}
