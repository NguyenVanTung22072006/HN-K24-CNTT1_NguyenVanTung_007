package com.banking.models.repositories;

import com.banking.models.entities.BankAccount;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface BankAccountRepository extends JpaRepository<BankAccount, Long> {

    /**
     * Tìm tài khoản ngân hàng dựa theo số tài khoản.
     */
    Optional<BankAccount> findByAccountNumber(String accountNumber);

    /**
     * Tìm tài khoản ngân hàng và áp dụng Pessimistic Write Lock để đảm bảo đồng bộ hóa số dư.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT b FROM BankAccount b WHERE b.accountNumber = :accountNumber")
    Optional<BankAccount> findByAccountNumberWithLock(@Param("accountNumber") String accountNumber);
}
