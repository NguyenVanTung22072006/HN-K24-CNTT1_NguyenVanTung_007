# Lịch sử Quá trình Triển khai Tính năng Daily Limit (Prompt History)

Tài liệu này ghi nhận toàn bộ trình tự các yêu cầu (prompts) từ người dùng, mục tiêu của từng bước, cùng các thay đổi chính tương ứng trong mã nguồn dự án.

---

## Danh sách các bước thực hiện

### Bước 1: Phân tích Cấu trúc Dự án hiện tại
*   **Yêu cầu sử dụng:** Phân tích các Entity hiện có, Repository, Security configuration, Global Exception Handler và cấu trúc package của dự án Spring Boot 3.2.4 hiện tại. Đề xuất phương án mở rộng thêm tính năng Daily Limit.
*   **Mục tiêu:** Nắm vững cấu trúc codebase của dự án Core Banking hiện có để đảm bảo mã viết mới tuân thủ đúng phong cách thiết kế cũ.
*   **Mô tả thay đổi chính:** Đọc và phân tích cấu trúc dự án hiện tại, đề xuất giải pháp tách biệt cấu hình hạn mức hàng ngày và lịch sử giao dịch chuyển tiền thông qua 2 thực thể mới là `DailyLimit` và `TransactionHistory`.

### Bước 2: Viết Tài liệu Đặc tả Yêu cầu Phần mềm (SRS)
*   **Yêu cầu sử dụng:** Tạo file `SRS.md` chuyên nghiệp bằng tiếng Việt mô tả đặc tả yêu cầu cho bài tập "Bổ sung tính năng Kiểm soát hạn mức chuyển tiền hàng ngày (Daily Limit)".
*   **Mục tiêu:** Thiết lập tài liệu nền tảng làm kim chỉ nam phát triển bao gồm quy tắc nghiệp vụ, ERD thực thể, thuật toán kiểm tra mã giả, thiết kế API và tối ưu hóa hiệu năng.
*   **Mô tả thay đổi chính:** Tạo mới file [SRS.md](file:///c:/Users/Administrator/Downloads/CoreBanking-main/CoreBanking-main/SRS.md) trong thư mục gốc của dự án.

### Bước 3: Thiết kế các Entity `TransactionHistory` và `DailyLimit`
*   **Yêu cầu sử dụng:** Thiết kế 2 Entity mới: `TransactionHistory` (lưu lịch sử giao dịch) và `DailyLimit` (quản lý hạn mức ngày và số dư đã dùng) sử dụng JPA, Lombok, có cấu hình Index và NamedQuery tối ưu cho việc tính tổng tiền.
*   **Mục tiêu:** Xây dựng cơ sở dữ liệu vững chắc, tối ưu hóa tốc độ truy vấn tính tổng và giải quyết bài toán Race Condition bằng cơ chế Khóa lạc quan (Optimistic Locking - `@Version`).
*   **Mô tả thay đổi chính:** 
    *   Tạo mới file thực thể [TransactionHistory.java](file:///c:/Users/Administrator/Downloads/CoreBanking-main/CoreBanking-main/src/main/java/com/banking/models/entities/TransactionHistory.java).
    *   Tạo mới file thực thể [DailyLimit.java](file:///c:/Users/Administrator/Downloads/CoreBanking-main/CoreBanking-main/src/main/java/com/banking/models/entities/DailyLimit.java).

### Bước 4: Viết các Repository cho Giao dịch & Hạn mức
*   **Yêu cầu sử dụng:** Viết Repository cho `TransactionHistory` để tìm tất cả giao dịch trong ngày và tính tổng tiền đã chuyển khoản thành công của tài khoản.
*   **Mục tiêu:** Tạo các truy vấn JPQL hiệu năng cao sử dụng chỉ mục đã thiết lập.
*   **Mô tả thay đổi chính:**
    *   Tạo mới Interface [TransactionHistoryRepository.java](file:///c:/Users/Administrator/Downloads/CoreBanking-main/CoreBanking-main/src/main/java/com/banking/models/repositories/TransactionHistoryRepository.java).
    *   Tạo mới Interface [DailyLimitRepository.java](file:///c:/Users/Administrator/Downloads/CoreBanking-main/CoreBanking-main/src/main/java/com/banking/models/repositories/DailyLimitRepository.java) hỗ trợ khóa bi quan (`Pessimistic Lock`).
    *   Cập nhật [BankAccountRepository.java](file:///c:/Users/Administrator/Downloads/CoreBanking-main/CoreBanking-main/src/main/java/com/banking/models/repositories/BankAccountRepository.java) hỗ trợ tìm kiếm tài khoản theo số tài khoản có khóa bi quan.

### Bước 5: Viết Service Nghiệp vụ Chuyển khoản (`TransferService`)
*   **Yêu cầu sử dụng:** Viết mã giả (pseudo-code) nghiệp vụ chuyển khoản trước, sau đó triển khai Service Java đầy đủ kiểm soát hạn mức ngày.
*   **Mục tiêu:** Thiết lập luồng nghiệp vụ chuyển khoản an toàn, kiểm tra tính hợp lệ số dư, hạn mức ngày còn lại và thực thi giao dịch trong một transaction nguyên tử `@Transactional`.
*   **Mô tả thay đổi chính:** Tạo mới lớp [TransferService.java](file:///c:/Users/Administrator/Downloads/CoreBanking-main/CoreBanking-main/src/main/java/com/banking/models/services/TransferService.java).

### Bước 6: Định nghĩa Exception & Cập nhật Exception Handler
*   **Yêu cầu sử dụng:** Tạo class `DailyLimitExceededException` trả về HTTP 429 hoặc 403 với thông báo phù hợp và viết `@ExceptionHandler` tương ứng.
*   **Mục tiêu:** Trả về thông báo lỗi chuẩn hóa và thân thiện với người dùng khi phát hiện giao dịch vượt hạn mức ngày.
*   **Mô tả thay đổi chính:**
    *   Tạo mới file ngoại lệ [DailyLimitExceededException.java](file:///c:/Users/Administrator/Downloads/CoreBanking-main/CoreBanking-main/src/main/java/com/banking/exceptions/DailyLimitExceededException.java) (HTTP 429).
    *   Cập nhật [GlobalExceptionHandler.java](file:///c:/Users/Administrator/Downloads/CoreBanking-main/CoreBanking-main/src/main/java/com/banking/advice/GlobalExceptionHandler.java) để bắt và xử lý ngoại lệ trên.

### Bước 7: Xây dựng REST API Controller (`TransferController`) và các DTO
*   **Yêu cầu sử dụng:** Viết 2 API: `POST /api/transfers` (chuyển khoản) và `PUT /api/accounts/{accountId}/daily-limit` (cập nhật hạn mức) kèm Request/Response DTO, Validation và Security kiểm tra quyền sở hữu tài khoản.
*   **Mục tiêu:** Tiếp nhận các yêu cầu HTTP từ Client, xác thực tính hợp lệ của dữ liệu đầu vào và kiểm tra quyền sở hữu tài khoản từ JWT token đăng nhập trước khi thực thi xử lý.
*   **Mô tả thay đổi chính:**
    *   Tạo mới 4 DTO truyền nhận dữ liệu: [TransferRequest.java](file:///c:/Users/Administrator/Downloads/CoreBanking-main/CoreBanking-main/src/main/java/com/banking/models/dto/TransferRequest.java), [TransferResponse.java](file:///c:/Users/Administrator/Downloads/CoreBanking-main/CoreBanking-main/src/main/java/com/banking/models/dto/TransferResponse.java), [UpdateDailyLimitRequest.java](file:///c:/Users/Administrator/Downloads/CoreBanking-main/CoreBanking-main/src/main/java/com/banking/models/dto/UpdateDailyLimitRequest.java), [DailyLimitResponse.java](file:///c:/Users/Administrator/Downloads/CoreBanking-main/CoreBanking-main/src/main/java/com/banking/models/dto/DailyLimitResponse.java).
    *   Tạo mới lớp điều khiển [TransferController.java](file:///c:/Users/Administrator/Downloads/CoreBanking-main/CoreBanking-main/src/main/java/com/banking/controllers/TransferController.java).

### Bước 8: Đánh giá mã nguồn & Đề xuất phương án tối ưu hóa
*   **Yêu cầu sử dụng:** Đánh giá toàn bộ code và đưa ra đề xuất tối ưu Caching, quản lý giao dịch, chỉ mục DB và viết các Test Cases quan trọng.
*   **Mục tiêu:** Đảm bảo hệ thống đạt độ tin cậy và hiệu năng đáp ứng tải cao trong môi trường Core Banking.
*   **Mô tả thay đổi chính:** Tạo tài liệu đánh giá và tối ưu hóa hệ thống chi tiết tại `review_and_proposals.md` nằm trong thư mục lưu trữ của Agent.
