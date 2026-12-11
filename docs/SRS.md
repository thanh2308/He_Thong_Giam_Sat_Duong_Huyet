# Đặc tả yêu cầu GlucoCare

## Căn cứ và phạm vi

Dựa trên tài liệu người dùng cung cấp `Flow_He_Thong_Giam_Sat_Duong_Huyet_A_Z.pdf` (6 trang) và tham khảo cấu trúc công nghệ của `D:/KLTN.zip` / `D:/KLTN/Leafy_*`.
Leafy là hệ thống nông nghiệp dùng MongoDB/microservices; không thể đổi tên thực thể cây thành bệnh nhân mà giữ nguyên nghiệp vụ. Bản này xây dựng mô hình y tế riêng, kế thừa lựa chọn React/Vite/TypeScript, React Native/Expo và Spring Boot từ bộ tham khảo. Không sao chép các module nông nghiệp, khóa API hoặc lịch sử Git của Leafy.

Ứng dụng đồ án dành cho người trưởng thành mắc đái tháo đường type 2. Ba luồng: đo glucose → kiểm tra → cảnh báo; mục tiêu → tối ưu khẩu phần → ghi thực tế; bữa ăn → liên kết lần đo → theo dõi phản hồi. Dữ liệu seed/simulator phải được nhận diện là giả lập. Không tự kê thuốc, đổi liều insulin, suy ra lượng đường từ ảnh hay dùng thực đơn để xử trí hạ glucose.

## Actor và quyền

| Actor | Quyền |
|---|---|
| Bệnh nhân | Xem hồ sơ của mình, nhập glucose, ghi bữa ăn, xem/xác nhận cảnh báo, ghi yêu cầu chuyển tiếp |
| Bác sĩ | Xem bệnh nhân được giao, thêm lần đo/nhật ký, phê duyệt mục tiêu, kết thúc cảnh báo đã được xác nhận |
| Chuyên gia dinh dưỡng | Xem bệnh nhân được giao và phê duyệt mục tiêu trong phạm vi đồ án |
| Quản trị viên | Quyền xem mọi bệnh nhân; không mặc nhiên có quyền phê duyệt chuyên môn |

Bản demo tạo hai bệnh nhân, một bác sĩ và quản trị ban đầu nếu chưa có ADMIN. Bác sĩ tạo thêm tài khoản/hồ sơ bệnh nhân và mục tiêu ban đầu; bác sĩ/chuyên gia được phân công cập nhật hồ sơ. ADMIN tạo chuyên viên, khóa/mở tài khoản, quản lý phân công và xem audit. Có đổi mật khẩu và thu hồi mọi phiên; trạng thái khóa được kiểm tra khi đăng nhập và xác thực bearer. Chưa có đăng ký công khai hoặc quên mật khẩu qua email.

## Yêu cầu và nghiệm thu

| Mã | Yêu cầu | Tiêu chí |
|---|---|---|
| AUTH-01 | Xác thực | BCrypt; bearer token ngẫu nhiên 256-bit, chỉ lưu SHA-256 trên DB; hết hạn 12h; logout thu hồi token |
| AUTH-02 | Hạn chế đăng nhập | Tối đa 10 lần sai/email/15 phút mỗi tiến trình; triển khai nhiều instance cần rate limit dùng chung |
| GLU-01 | Đơn vị | Nhận mg/dL hoặc mmol/L, chuẩn hóa ×18.0182, làm tròn 0.1 mg/dL, giữ đơn vị gốc |
| GLU-02 | Validation | Số trong khoảng nhập 20–600 mg/dL, thời điểm không quá tương lai 60 giây; enum nguồn, chất lượng, bối cảnh |
| GLU-03 | Chống trùng | Unique patient/idempotency key; xung đột payload trả 409; chặn trùng thời điểm/giá trị/nguồn |
| ALT-01 | Ngưỡng | <54 mức 2; [54,70) mức 1; cần hỗ trợ là quy tắc độc lập với giá trị; CGM nghi vấn yêu cầu xác minh |
| ALT-02 | Tăng glucose | So với mục tiêu trước/sau ăn; ≥300 kèm triệu chứng cần đánh giá khẩn; không gọi mọi >180 là cấp cứu |
| ALT-03 | Trạng thái | PENDING → DELIVERED hoặc ACKNOWLEDGED → RESOLVED; bệnh nhân không được tự resolve |
| ALT-04 | Truyền thông | Lưu sự kiện độc lập với engine dinh dưỡng; Web/Mobile polling 15 giây; chuyển tiếp chỉ ghi timestamp, chưa gửi ra ngoài |
| NUT-01 | Ràng buộc | OR-Tools CP-SAT, gram rời rạc 25g, dầu 5g; một nguồn tinh bột, đạm, rau, dầu; ≥20g protein; carb/kcal theo mục tiêu |
| NUT-02 | An toàn dữ liệu | Loại dị ứng có quy tắc; dị ứng không nhận diện/bệnh nền ngoài phạm vi thì từ chối. Không có lời giải thì trả danh sách rỗng |
| NUT-03 | Tính toán | Carb và kcal theo gram/100; nguồn và trạng thái chế biến đi cùng mỗi món; không cộng GI thành GI bữa ăn |
| MEAL-01 | Nhật ký | API tính lại dinh dưỡng từ ID/gram đáng tin cậy; không nhận tổng dinh dưỡng do client tự cung cấp |
| MEAL-02 | Liên kết | Trước ăn trong 30 phút; sau ăn 60–120 phút từ bắt đầu ăn; hỗ trợ cả lần đo có trước lẫn sau lúc tạo nhật ký |
| TARGET-01 | Phiên bản | Chuyên viên được giao mới duyệt; giữ toàn bộ phiên bản; alert/plan gắn target ID sử dụng khi tạo |
| DEMO-01 | Simulator | Chỉ bật bằng cấu hình; phát 112,125,158,174,151,128; kịch bản 65 và 48 riêng; reset chỉ xóa readings SIMULATOR và liên kết phụ thuộc |

## Phi chức năng và giới hạn

- Thời gian lưu UTC; Web hiển thị múi giờ trình duyệt, Mobile theo thiết bị.
- Không lưu token Web trong localStorage; Mobile native lưu token bằng Expo SecureStore.
- Không gửi dữ liệu lên dịch vụ AI. Alert Engine vẫn hoạt động khi Nutrition Engine mất kết nối.
- PostgreSQL là cấu hình chính; H2 profile `local` phục vụ chạy máy cá nhân và test.
- Có nhật ký xem hồ sơ/lần đo và các thay đổi nghiệp vụ chính. Chưa phải audit bất biến hoặc nhật ký truy cập y tế đầy đủ.
- Cần HTTPS, cấu hình quản lý secrets, sao lưu, giám sát và chuyên gia duyệt trước khi tiếp xúc dữ liệu thật.
- FCM/SMS/cuộc gọi, thiết bị CGM thật, đồng bộ ngoại tuyến và quản trị vòng đời người dùng đầy đủ chưa thuộc bản chạy thử này.
- Chưa có Figma; giao diện triển khai trực tiếp bằng mã. Chưa đánh giá hiệu quả lâm sàng, AI, độ trễ push hay độ chính xác trên bệnh nhân thật.

## Bổ sung kỹ thuật ngày 04/11/2026

### Yêu cầu bổ sung

- BEDTIME được hỗ trợ ở lần đo và bộ lọc.
- CSV toàn bộ có trần 10.000 và không cắt ngầm.
- Queue reading native phải tách bệnh nhân, giữ timestamp/key và không xóa khi chưa xác nhận.
- Push ticket/receipt tách khỏi trạng thái xử lý cảnh báo, không bảo đảm thiết bị đã nhận.
- Catalog có phiên bản và review hồ sơ nguồn, không đồng nghĩa phê duyệt lâm sàng.

Xem [nghiệm thu 92 mục](CHECKLIST_NGHIEM_THU_92_MUC.md) và [vận hành](VAN_HANH_VA_NGHIEM_THU.md).
