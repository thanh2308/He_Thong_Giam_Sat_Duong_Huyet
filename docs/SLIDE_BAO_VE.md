# GLUCOCARE - BẢN THUYẾT TRÌNH

## 1. GlucoCare

Giám sát glucose, cảnh báo và khẩu phần cá nhân hóa.

- Web cho bệnh nhân, chuyên viên và quản trị.
- Mobile bệnh nhân, API Spring Boot và engine CP-SAT.
- Phạm vi đồ án với dữ liệu giả lập.

## 2. Bài toán và luồng chính

- Bệnh nhân ghi glucose theo thời điểm và bối cảnh.
- Hệ thống lưu, kiểm tra và tạo cảnh báo.
- Chọn khẩu phần theo mục tiêu đã duyệt.
- Ghi lượng ăn thực tế, liên kết reading trước/sau ăn.
- Chuyên viên được phân công xem kết quả.

## 3. Kiến trúc triển khai

- React / Expo → API Spring Boot → PostgreSQL.
- Backend gọi FastAPI + OR-Tools trong network nội bộ.
- Nginx phục vụ Web và chuyển API.
- Flyway V1-V4 quản lý schema và bổ sung chức năng.
- Docker Compose tách môi trường kiểm thử.

## 4. Glucose và cảnh báo

- Giữ giá trị gốc, chuẩn hóa mg/dL và thời điểm UTC.
- Chống trùng bằng idempotency key và khóa theo bệnh nhân.
- Thống kê toàn bộ bộ lọc; CSV tối đa 10.000 lần đo/lượt.
- Xác nhận đã xem không tự kết thúc cảnh báo.
- Cảnh báo hoạt động độc lập với engine dinh dưỡng.

## 5. Khẩu phần và dữ liệu nguồn

- Tối đa ba phương án thỏa mục tiêu carb/kcal và dị ứng.
- Thay gram → tính lại macro; Backend tính lại khi lưu.
- Catalog có bản nháp, phiên bản, duyệt nguồn và audit.
- Snapshot bảo vệ dinh dưỡng của kế hoạch cũ.
- Confidence là độ đầy đủ hồ sơ, không phải xác suất y khoa.

## 6. Mobile và thông báo

- Hàng đợi tách theo bệnh nhân, giữ nguyên khóa retry.
- Native lưu SecureStore; chỉ xóa sau xác nhận của máy chủ.
- Có mã đăng ký push và lập lịch nhắc sau ăn.
- Ticket/receipt tách khỏi trạng thái xử lý cảnh báo.
- Gửi thật cần cấu hình dịch vụ và kiểm chứng thiết bị.

## 7. Bằng chứng kiểm thử

- Baseline: 37 Backend test, 6 pytest và Mobile typecheck đạt.
- Đã ghi nhận lượt mở rộng: 49 JUnit H2, 15 pytest đạt.
- Trình duyệt: 7 ca, bốn vai trò, CSV và ba viewport.
- Compose: 13 nhóm smoke + 6 nhóm quản trị qua hai đường.
- Backup/restore thành công; đối chiếu bản nghiệm thu cuối.

## 8. Kịch bản trình diễn

- Đăng nhập bệnh nhân, ghi glucose và xác nhận cảnh báo.
- Tạo gợi ý, thay gram, lưu bữa ăn demo.
- Start → Pause → Tiếp tục để liên kết trước/sau ăn.
- Bác sĩ xem hồ sơ; quản trị cấp/thu hồi phân công.
- Dùng video và báo cáo kiểm thử nếu môi trường gián đoạn.

## 9. Giới hạn và bước tiếp theo

- Chưa có phê duyệt chuyên môn hoặc hiệu quả lâm sàng.
- Chưa kết nối CGM/SMBG hoặc mô hình ML đã kiểm định.
- Chưa chứng nhận gửi push thật, staging HTTPS và iOS.
- Mở rộng thực phẩm phải có nguồn đối chiếu và người duyệt.
- 92 mục được theo dõi riêng, không tự đánh dấu hoàn tất.
