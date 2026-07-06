package com.banking.exceptions;

public class DailyLimitExceededException extends BusinessException {

    public DailyLimitExceededException() {
        super(429, "Quý khách đã vượt hạn mức giao dịch trong ngày.");
    }

    public DailyLimitExceededException(String message) {
        super(429, message);
    }
}
