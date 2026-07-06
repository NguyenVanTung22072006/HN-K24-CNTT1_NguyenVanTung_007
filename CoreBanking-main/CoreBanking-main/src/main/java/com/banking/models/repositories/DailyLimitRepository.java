package com.banking.models.repositories;

import com.banking.models.entities.BankAccount;
import com.banking.models.entities.DailyLimit;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface DailyLimitRepository extends JpaRepository<DailyLimit, Long> {

    /**
     * Tìm cấu hình hạn mức ngày theo tài khoản ngân hàng.
     *
     * @param bankAccount Đối tượng tài khoản ngân hàng
     * @return Optional chứa DailyLimit nếu tìm thấy
     */
    Optional<DailyLimit> findByBankAccount(BankAccount bankAccount);

    /**
     * Tìm cấu hình hạn mức ngày và áp dụng Pessimistic Lock (Khóa bi quan) để đảm bảo đồng bộ hóa dưới tải cao.
     *
     * @param bankAccount Đối tượng tài khoản ngân hàng
     * @return Optional chứa DailyLimit được lock ghi
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT d FROM DailyLimit d WHERE d.bankAccount = :bankAccount")
    Optional<DailyLimit> findByBankAccountWithLock(@Param("bankAccount") BankAccount bankAccount);
}
