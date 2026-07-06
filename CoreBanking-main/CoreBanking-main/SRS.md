# Software Requirements Specification (SRS)
## Tính năng: Kiểm soát Hạn mức Chuyển tiền Hàng ngày (Daily Limit)

Tài liệu Mô tả Yêu cầu Phần mềm (SRS) này đặc tả các yêu cầu nghiệp vụ, thiết kế kỹ thuật, cấu trúc dữ liệu và phương án tối ưu hóa cho tính năng kiểm soát hạn mức chuyển tiền hàng ngày (Daily Limit) thuộc hệ thống Core Banking Spring Boot.

---

## 1. Giới thiệu & Mục tiêu

### 1.1. Giới thiệu
Trong hệ thống ngân hàng, việc quản lý rủi ro giao dịch là vô cùng quan trọng. Tính năng **Daily Limit (Hạn mức hàng ngày)** giới hạn tổng số tiền mà một tài khoản thanh toán hoặc một khách hàng được phép chuyển đi trong một ngày (từ 00:00:00 đến 23:59:59).

### 1.2. Mục tiêu
*   **Ngăn chặn thất thoát tài sản:** Hạn chế thiệt hại tối đa trong trường hợp tài khoản của khách hàng bị xâm nhập hoặc đánh cắp thông tin.
*   **Tuân thủ quy định pháp lý:** Đáp ứng các quy định của Ngân hàng Nhà nước về hạn mức giao dịch trực tuyến đối với từng phân khúc khách hàng.
*   **Đảm bảo hiệu năng & tính chính xác:** Thiết kế giải pháp kiểm tra hạn mức với độ trễ thấp ($<50\text{ms}$) và đảm bảo tính nhất quán dữ liệu dưới tải cao (concurrency).

---

## 2. Phân tích Yêu cầu Nghiệp vụ (Business Requirements)

### 2.1. Quy tắc Nghiệp vụ (Business Rules)
1.  **Phạm vi áp dụng:** Áp dụng cho các giao dịch chuyển khoản đi (Outward Transfer). Không áp dụng cho giao dịch nạp tiền (Deposit) hoặc chuyển khoản đến (Inward Transfer).
2.  **Chu kỳ hạn mức:** Hạn mức được tính theo ngày dương lịch (reset về 0 vào lúc 00:00:00 mỗi ngày theo múi giờ hệ thống - GMT+7).
3.  **Hạn mức mặc định:** Khi một tài khoản được tạo mới, hệ thống tự động gán hạn mức mặc định (ví dụ: $50,000,000\text{ VND/ngày}$).
4.  **Hạn mức tùy chỉnh:** Khách hàng hoặc Admin hệ thống có thể thay đổi hạn mức hàng ngày tối đa của tài khoản (không vượt quá hạn mức trần của gói tài khoản đó).
5.  **Nguyên tắc trừ hạn mức:** Hạn mức chỉ bị trừ (cộng dồn vào số tiền đã dùng trong ngày) khi giao dịch chuyển tiền được thực hiện **Thành công (SUCCESS)**.

### 2.2. Luồng Nghiệp vụ Chính (Happy Path)
1.  Khách hàng yêu cầu chuyển khoản số tiền $A$ từ tài khoản nguồn $S$ sang tài khoản đích $D$.
2.  Hệ thống xác thực thông tin và kiểm tra trạng thái hoạt động của tài khoản $S$ và $D$.
3.  Hệ thống kiểm tra số dư khả dụng của tài khoản $S$: $\text{Số dư} \ge A$.
4.  Hệ thống kiểm tra hạn mức ngày của tài khoản $S$: $\text{Số tiền đã chuyển hôm nay} + A \le \text{Hạn mức tối đa ngày}$.
5.  Nếu thỏa mãn, hệ thống thực hiện trừ tiền tài khoản $S$, cộng tiền tài khoản $D$, ghi nhận giao dịch thành công và cập nhật số tiền đã sử dụng trong ngày của $S$.

---

## 3. Thiết kế Cấu trúc Dữ liệu (Data Model)

Để đảm bảo hiệu năng tối ưu, chúng ta thiết kế hai Entity riêng biệt:
1.  `TransactionHistory`: Lưu trữ nhật ký chi tiết tất cả giao dịch phục vụ đối soát, sao kê.
2.  `DailyLimit`: Lưu trữ cấu hình hạn mức và số tiền đã sử dụng trong ngày hiện tại của tài khoản nhằm tăng tốc độ truy vấn (tránh quét toàn bộ bảng giao dịch).

### 3.1. Entity `DailyLimit`
Lưu trữ thông tin hạn mức cấu hình và số tiền đã chi tiêu trong ngày của mỗi tài khoản.

| Thuộc tính (Field) | Kiểu dữ liệu | Ràng buộc | Mô tả |
| :--- | :--- | :--- | :--- |
| `id` | `Long` | Primary Key, Auto Increment | Khóa chính |
| `bankAccount` | `BankAccount` | One-To-One, `nullable = false` | Liên kết với tài khoản ngân hàng |
| `dailyLimitAmount`| `BigDecimal` | `precision = 19, scale = 4` | Hạn mức giao dịch tối đa trong ngày |
| `usedAmount` | `BigDecimal` | `precision = 19, scale = 4`, Default `0.00` | Số tiền đã giao dịch thành công trong ngày |
| `lastUpdatedDate` | `LocalDate` | `nullable = false` | Ngày ghi nhận giao dịch gần nhất (dùng để reset `usedAmount`) |
| `version` | `Long` | `@Version` | Phục vụ khóa lạc quan (Optimistic Locking) chống race condition |

### 3.2. Entity `TransactionHistory`
Lưu trữ chi tiết các giao dịch tài chính phát sinh trong hệ thống.

| Thuộc tính (Field) | Kiểu dữ liệu | Ràng buộc | Mô tả |
| :--- | :--- | :--- | :--- |
| `id` | `Long` | Primary Key, Auto Increment | Khóa chính |
| `transactionCode` | `String` | Unique, `length = 50`, `nullable = false`| Mã giao dịch duy nhất (sinh tự động) |
| `sourceAccount` | `BankAccount` | Many-To-One, `nullable = false` | Tài khoản nguồn (người chuyển) |
| `destinationAccount`| `BankAccount` | Many-To-One, `nullable = false` | Tài khoản đích (người nhận) |
| `amount` | `BigDecimal` | `precision = 19, scale = 4`, `nullable = false` | Số tiền giao dịch |
| `currency` | `String` | `length = 10`, Default `"VND"` | Loại tiền tệ |
| `description` | `String` | `length = 255` | Nội dung chuyển khoản |
| `status` | `Enum` | `SUCCESS`, `FAILED`, `PENDING` | Trạng thái giao dịch |
| `createdAt` | `LocalDateTime`| `nullable = false` | Thời điểm phát sinh giao dịch |

### 3.3. Sơ đồ Mối quan hệ Entity (ERD)

```mermaid
classDiagram
    class Customer {
        Long id
        String fullName
        String email
        String phoneNumber
        CustomerStatus status
    }

    class BankAccount {
        Long id
        String accountNumber
        BigDecimal balance
        AccountStatus status
        LocalDateTime createdAt
    }

    class DailyLimit {
        Long id
        BigDecimal dailyLimitAmount
        BigDecimal usedAmount
        LocalDate lastUpdatedDate
        Long version
    }

    class TransactionHistory {
        Long id
        String transactionCode
        BigDecimal amount
        String description
        TransactionStatus status
        LocalDateTime createdAt
    }

    Customer "1" --> "N" BankAccount : owns
    BankAccount "1" <--> "1" DailyLimit : configured_by
    BankAccount "1" --> "N" TransactionHistory : source_of
    BankAccount "1" --> "N" TransactionHistory : destination_of
```

---

## 4. Thuật toán kiểm tra Daily Limit

Dưới đây là thuật toán kiểm tra và cập nhật hạn mức hàng ngày dưới dạng mã giả chi tiết (Pseudo-code) nhằm đảm bảo tính toàn vẹn dữ liệu trong môi trường đồng thời (concurrent):

```text
FUNCTION verifyAndProcessTransfer(sourceAccNo, destAccNo, transferAmount, desc):
    START TRANSACTION
    
    // 1. Khóa ghi tài khoản nguồn và đích để tránh Deadlock và Race Condition số dư
    sourceAccount = SELECT FOR UPDATE FROM BankAccount WHERE accountNumber = sourceAccNo
    destAccount = SELECT FOR UPDATE FROM BankAccount WHERE accountNumber = destAccNo
    
    IF sourceAccount IS NULL OR destAccount IS NULL:
        THROW BusinessException(404, "Tài khoản không tồn tại")
        
    IF sourceAccount.status != ACTIVE OR destAccount.status != ACTIVE:
        THROW BusinessException(400, "Tài khoản đang bị khóa hoặc không hoạt động")
        
    IF sourceAccount.balance < transferAmount:
        THROW BusinessException(400, "Số dư tài khoản không đủ")

    // 2. Lấy thông tin hạn mức (áp dụng Pessimistic Write Lock để đảm bảo tính nhất quán)
    dailyLimit = SELECT FOR UPDATE FROM DailyLimit WHERE bankAccount = sourceAccount
    
    IF dailyLimit IS NULL:
        // Khởi tạo hạn mức mặc định nếu chưa tồn tại cấu hình
        dailyLimit = CREATE DailyLimit(
            bankAccount = sourceAccount,
            dailyLimitAmount = 50000000.00,
            usedAmount = 0.00,
            lastUpdatedDate = TODAY
        )
        INSERT INTO DailyLimit(dailyLimit)
        
    // 3. Kiểm tra chuyển ngày mới để reset hạn mức đã sử dụng
    IF dailyLimit.lastUpdatedDate != TODAY:
        dailyLimit.usedAmount = 0.00
        dailyLimit.lastUpdatedDate = TODAY
        
    // 4. Kiểm tra hạn mức giao dịch ngày
    IF dailyLimit.usedAmount + transferAmount > dailyLimit.dailyLimitAmount:
        THROW BusinessException(400, "Giao dịch vượt quá hạn mức chuyển khoản hàng ngày")
        
    // 5. Thực hiện trừ tiền tài khoản nguồn và cộng tiền tài khoản đích
    sourceAccount.balance = sourceAccount.balance - transferAmount
    destAccount.balance = destAccount.balance + transferAmount
    UPDATE BankAccount SET balance = sourceAccount.balance WHERE id = sourceAccount.id
    UPDATE BankAccount SET balance = destAccount.balance WHERE id = destAccount.id
    
    // 6. Cập nhật hạn mức đã dùng
    dailyLimit.usedAmount = dailyLimit.usedAmount + transferAmount
    UPDATE DailyLimit SET usedAmount = dailyLimit.usedAmount, lastUpdatedDate = TODAY WHERE id = dailyLimit.id
    
    // 7. Ghi nhận nhật ký giao dịch thành công
    txHistory = CREATE TransactionHistory(
        transactionCode = GENERATE_UNIQUE_CODE(),
        sourceAccount = sourceAccount,
        destinationAccount = destAccount,
        amount = transferAmount,
        status = SUCCESS,
        description = desc,
        createdAt = NOW
    )
    INSERT INTO TransactionHistory(txHistory)
    
    COMMIT TRANSACTION
    RETURN txHistory
```

---

## 5. API Design

Dưới đây là đặc tả chi tiết của 2 API chính phục vụ tính năng này. Cả hai API đều kế thừa cấu trúc dữ liệu trả về thông qua lớp [ApiResponse](file:///c:/Users/Administrator/Downloads/CoreBanking-main/CoreBanking-main/src/main/java/com/banking/advice/ApiResponse.java) thống nhất của dự án.

### 5.1. API Thực hiện chuyển khoản (Money Transfer)
API này dùng để gửi yêu cầu chuyển khoản và tự động kiểm tra hạn mức Daily Limit.

*   **HTTP Method:** `POST`
*   **Path:** `/api/v1/transfers`
*   **Headers:**
    *   `Authorization: Bearer <JWT_TOKEN>`
    *   `Content-Type: application/json`

*   **Request Body:**
```json
{
  "sourceAccountNumber": "1029384756",
  "destinationAccountNumber": "5647382901",
  "amount": 15000000.0000,
  "description": "Chuyen tien thanh toan hoa don"
}
```

*   **Response (Thành công - 200 OK):**
```json
{
  "code": 200,
  "message": "Giao dịch chuyển tiền thực hiện thành công",
  "data": {
    "transactionCode": "TX2026070689475",
    "sourceAccountNumber": "1029384756",
    "destinationAccountNumber": "5647382901",
    "amount": 15000000.0000,
    "status": "SUCCESS",
    "createdAt": "2026-07-06T13:00:00"
  }
}
```

---

### 5.2. API Cập nhật hạn mức ngày (Update Daily Limit Config)
API dành cho khách hàng hoặc quản trị viên (Admin) điều chỉnh hạn mức ngày tối đa của tài khoản.

*   **HTTP Method:** `PUT`
*   **Path:** `/api/v1/bankAccounts/{accountNumber}/daily-limit`
*   **Headers:**
    *   `Authorization: Bearer <JWT_TOKEN>`
    *   `Content-Type: application/json`

*   **Request Body:**
```json
{
  "dailyLimitAmount": 100000000.0000
}
```

*   **Response (Thành công - 200 OK):**
```json
{
  "code": 200,
  "message": "Cập nhật hạn mức chuyển tiền hàng ngày thành công",
  "data": {
    "accountNumber": "1029384756",
    "dailyLimitAmount": 100000000.0000,
    "lastUpdatedDate": "2026-07-06"
  }
}
```

---

## 6. Xử lý ngoại lệ (Exception Handling)

Khi xảy ra các vi phạm về hạn mức hoặc các nghiệp vụ liên quan, hệ thống sẽ sử dụng lớp ngoại lệ kế thừa từ [BusinessException](file:///c:/Users/Administrator/Downloads/CoreBanking-main/CoreBanking-main/src/main/java/com/banking/exceptions/BusinessException.java) để ném ra lỗi. Lỗi này sẽ tự động được xử lý bởi [GlobalExceptionHandler](file:///c:/Users/Administrator/Downloads/CoreBanking-main/CoreBanking-main/src/main/java/com/banking/advice/GlobalExceptionHandler.java).

### Các trường hợp ngoại lệ chính:
1.  **Vượt quá hạn mức ngày (400 Bad Request):**
    *   *Nguyên nhân:* Tổng số tiền đã dùng trong ngày + số tiền chuyển khoản hiện tại vượt quá `dailyLimitAmount`.
    *   *Response body trả về:*
    ```json
    {
      "code": 400,
      "message": "Giao dịch vượt quá hạn mức chuyển khoản hàng ngày",
      "data": null
    }
    ```
2.  **Tài khoản nguồn hoặc đích không khả dụng (404 Not Found):**
    *   *Nguyên nhân:* Không tìm thấy tài khoản ngân hàng tương ứng với số tài khoản được truyền vào.
    *   *Response body trả về:*
    ```json
    {
      "code": 404,
      "message": "Tài khoản nguồn không tồn tại",
      "data": null
    }
    ```
3.  **Xung đột dữ liệu đồng thời - Concurrency Conflict (409 Conflict):**
    *   *Nguyên nhân:* Xảy ra lỗi khóa lạc quan (Optimistic Lock) hoặc khóa bi quan khi có nhiều giao dịch cố gắng thay đổi số dư và hạn mức cùng lúc.
    *   *Response body trả về:*
    ```json
    {
      "code": 409,
      "message": "Hệ thống đang xử lý giao dịch khác trên tài khoản này, vui lòng thử lại sau",
      "data": null
    }
    ```

---

## 7. Tối ưu hiệu năng (Performance Optimization)

Để phục vụ hàng triệu giao dịch mỗi ngày trong hệ thống ngân hàng cốt lõi, kiến trúc kiểm soát hạn mức được thiết kế tối ưu hóa tại các điểm sau:

### 7.1. Database Indexing
Thiết lập các chỉ mục (Indexes) trên cơ sở dữ liệu để tối ưu tốc độ đọc/ghi:
*   `DailyLimit`: Đánh Unique Index trên trường `bank_account_id`. Việc kiểm tra hạn mức chỉ mất $O(1)$ thời gian truy vấn bản ghi hạn mức thay vì thực hiện truy vấn hàm `SUM()` trên bảng giao dịch lịch sử chứa hàng triệu bản ghi.
*   `TransactionHistory`: Đánh Composite Index trên cặp `(source_account_id, created_at)` để tối ưu hóa trường hợp cần thống kê hoặc đối soát lịch sử giao dịch phát sinh trong ngày.

### 7.2. Giải pháp chống Race Condition (Concurrency Control)
Đối với giao dịch tài chính, việc bảo vệ tính nhất quán dữ liệu (data consistency) là ưu tiên số một.
*   **Pessimistic Locking (Khóa bi quan):** Sử dụng `@Lock(LockModeType.PESSIMISTIC_WRITE)` của JPA khi truy vấn đối tượng `BankAccount` và `DailyLimit`. Cách này khóa các dòng tương ứng ở mức Database (`SELECT FOR UPDATE`), ngăn chặn các luồng giao dịch khác đọc và ghi đồng thời cho đến khi transaction hiện tại được `COMMIT` hoặc `ROLLBACK`. Phương án này loại bỏ hoàn toàn rủi ro chuyển tiền vượt hạn mức khi nhấn nút chuyển khoản liên tục.

### 7.3. Cấu hình Caching (Bộ nhớ đệm)
*   **Cache cấu hình hạn mức tối đa:** Giá trị `dailyLimitAmount` có thể được cache bằng Redis hoặc Caffeine Cache vì thông tin này rất ít khi thay đổi (chỉ khi khách hàng yêu cầu thay đổi hạn mức).
*   **Lưu ý quan trọng:** Không được phép cache giá trị `usedAmount` (số tiền đã dùng) trong ngày nếu không có cơ chế phân tán đồng bộ tin cậy (như Redisson Distributed Lock) để tránh lỗi không đồng bộ giữa bộ nhớ cache và database dẫn tới việc bypass hạn mức. Mặc định, giá trị này sẽ được cập nhật trực tiếp trong transaction cùng với số dư tài khoản.
