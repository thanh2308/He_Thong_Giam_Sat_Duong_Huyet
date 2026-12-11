# Quản trị tài khoản, phân công và lịch sử đo

## Tài khoản quản trị ban đầu

Khi bật demo, hệ thống tạo `admin@glucocare.vn` nếu chưa có bất kỳ tài khoản ADMIN nào. Mật khẩu lấy từ `DEMO_PASSWORD`; profile local mặc định `Demo@123456`. Khởi động lại không đổi mật khẩu quản trị đã lưu.

Ở môi trường không bật demo, tạo quản trị đầu tiên bằng hai biến `ADMIN_BOOTSTRAP_EMAIL` và `ADMIN_BOOTSTRAP_PASSWORD`. Mật khẩu phải có ít nhất 10 ký tự và không vượt quá 72 byte UTF-8. Chỉ đặt các biến này qua môi trường/secrets; không ghi mật khẩu thật vào Git. Sau khi tạo quản trị, đăng nhập và đổi mật khẩu; có thể bỏ cấu hình bootstrap trong lần triển khai sau.

Nếu database đã có một ADMIN, bootstrap không tạo lại, mở khóa hoặc đặt lại mật khẩu. Khôi phục tài khoản quản trị bị mất quyền cần quy trình vận hành riêng; chưa có luồng quên mật khẩu qua email.

## Các thao tác trên Web

1. Đăng nhập quản trị, mở **Quản trị hệ thống**.
2. Tìm tài khoản theo tên/email, lọc vai trò và chuyển trang.
3. Nhập lý do trước khi khóa/mở tài khoản. Khóa thu hồi toàn bộ phiên; mở lại yêu cầu đăng nhập mới. Không được tự khóa tài khoản đang quản trị.
4. Tạo bác sĩ hoặc chuyên gia dinh dưỡng với mật khẩu ban đầu. Tài khoản mới chưa có quyền xem bệnh nhân.
5. Chọn chuyên viên đang hoạt động và bệnh nhân để thêm phân công. Gửi lại cùng phân công không tạo bản ghi trùng.
6. Gỡ phân công để thu hồi quyền truy cập bệnh nhân đó; các quyền với bệnh nhân khác vẫn giữ nguyên.
7. Xem nhật ký gần đây; lý do thay đổi trạng thái và đối tượng thao tác được ghi, mật khẩu không được ghi vào audit.

ADMIN có quyền quản trị và xem hồ sơ theo chính sách hiện tại, nhưng không được duyệt mục tiêu hoặc kết thúc cảnh báo như vai trò chuyên môn. Giao diện phân công tìm theo tên/email trên server, lấy tối đa 100 kết quả mỗi vai trò trong mỗi lần tìm; nhập email cụ thể để tìm chuyên viên trong danh sách lớn.

## API quản trị

Mọi endpoint sau yêu cầu token ADMIN:

| Endpoint                                                     | Nội dung                                                             |
| ------------------------------------------------------------ | -------------------------------------------------------------------- |
| `GET /api/v1/admin/users?page=0&size=20&q=&role=`            | Danh sách an toàn; không có password hash hoặc token                 |
| `POST /api/v1/admin/users`                                   | Tạo DOCTOR/NUTRITIONIST; body gồm email, name, role, initialPassword |
| `PATCH /api/v1/admin/users/{id}/status`                      | Body gồm enabled và reason bắt buộc                                  |
| `GET /api/v1/admin/assignments`                              | Danh sách phân công và trạng thái chuyên viên                        |
| `POST /api/v1/admin/assignments`                             | Body gồm clinicianId và patientId                                    |
| `DELETE /api/v1/admin/assignments/{clinicianId}/{patientId}` | Gỡ phân công                                                         |
| `GET /api/v1/admin/audit?page=0&size=20`                     | Nhật ký có phân trang                                                |

Trang bắt đầu từ 0, size trong khoảng 1–100. Phân trang trả `items`, `total`, `page`, `size`, `totalPages`. Vai trò khi tạo chuyên viên chỉ nhận DOCTOR/NUTRITIONIST, không cho tự nâng quyền thành ADMIN qua endpoint này.

## Lịch sử và thống kê glucose

API danh sách cũ `GET /api/v1/patients/{id}/readings` vẫn giữ để tương thích với Mobile và dashboard. API mới:

```text
GET /api/v1/patients/{id}/readings/page?page=0&size=20
GET /api/v1/patients/{id}/readings/summary
GET /api/v1/patients/{id}/readings/export
```

Các endpoint này nhận bộ lọc `from`, `to` (ISO 8601 có múi giờ), `context` và `source`. Bắt đầu/kết thúc là thời điểm chính xác, bao gồm hai mốc biên; không tự kéo dài ngày kết thúc. Bối cảnh/nguồn không hợp lệ hoặc khoảng thời gian đảo ngược trả 400. Người không được phân quyền cho bệnh nhân trả 403.

Thống kê trả tổng bản ghi, số hợp lệ, trung bình/min/max của bản ghi VALID, số nằm trong mục tiêu, tỷ lệ nằm trong mục tiêu, số thấp theo quy tắc hệ thống và phiên bản mục tiêu dùng để tính. Những phép tính này dùng **mục tiêu hiện tại**, không hồi dựng mục tiêu lịch sử tại từng lần đo; đây là tỷ lệ bản ghi, **không phải CGM time-in-range**.

Trên Web → Lịch sử đo, chọn thời gian/bối cảnh/nguồn rồi áp dụng bộ lọc. Thống kê tính trên toàn bộ kết quả phù hợp, không chỉ trang đang xem. Có hai nút xuất **trang hiện tại** và **toàn bộ kết quả lọc**. Xuất toàn bộ giới hạn 10.000 reading; vượt giới hạn trả 422 và yêu cầu thu hẹp bộ lọc, không cắt dữ liệu ngầm. Xuất có kiểm quyền và audit EXPORT_READINGS_CSV.

## Thay đổi schema và phiên đăng nhập

[Migration V2](../backend/src/main/resources/db/migration/V2__account_status_and_audit_details.sql) bổ sung `users.enabled`, `audit_logs.details` và index audit. Tài khoản cũ mặc định hoạt động; migration không xóa hồ sơ, mật khẩu hay dữ liệu glucose.

Đăng nhập và xác thực bearer đều kiểm tra enabled. Web/Mobile xóa trạng thái phiên khi nhận 401 từ phiên hiện tại; đăng xuất vẫn xóa dữ liệu phiên trên client ngay cả khi API không phản hồi thành công. Request cũ không được phép xóa phiên mới chỉ vì trả về muộn. Native dùng [hàng đợi token](../shared/session-store.ts) và so sánh token trước khi xóa; ba kiểm thử concurrency được lưu trong [test-session-store.mjs](../scripts/test-session-store.mjs). Kiểm thử logic này không thay thế việc kiểm tra SecureStore trên thiết bị thật.

## Kiểm thử

- [AdminAndHistoryTest](../backend/src/test/java/vn/glucocare/AdminAndHistoryTest.java): quyền ADMIN, khóa/mở, thu hồi phiên, phân công, bộ lọc, phân trang và thống kê.
- [NutritionOutageTest](../backend/src/test/java/vn/glucocare/NutritionOutageTest.java): lỗi kết nối engine thực vẫn cho phép lưu glucose và tạo cảnh báo.
- [DisabledDemoTest](../backend/src/test/java/vn/glucocare/DisabledDemoTest.java): người dùng đã xác thực vẫn không sử dụng simulator khi demo tắt.
- [admin-smoke.mjs](../scripts/admin-smoke.mjs): kiểm tra HTTP quản trị/lịch sử, giữ lại tài khoản chuyên viên giả lập đã khóa để đối chiếu audit.
- [smoke.mjs](../scripts/smoke.mjs): mỗi lần chạy tạo hồ sơ kiểm thử riêng để các bữa/mục tiêu demo cũ không làm sai kết quả liên kết.

```powershell
node scripts/admin-smoke.mjs
node scripts/smoke.mjs
```

Chỉ dùng smoke test với môi trường demo. Các script tạo dữ liệu giả lập, không xóa hoặc đặt lại mục tiêu tài khoản demo A/B.

## Bổ sung ngày 04/11/2026

- Có bối cảnh BEDTIME (Trước ngủ), thời điểm đo/bữa ăn cùng chuẩn mili giây.
- V3 thêm thiết bị và bản ghi phân phối push; V4 thêm catalog thực phẩm có phiên bản. Duyệt hồ sơ nguồn không phải duyệt lâm sàng.
- Yêu cầu chuyển tiếp ghi alert ID, actor và RECORDED_NOT_SENT; retry giữ timestamp đầu tiên.
- Xem [vận hành/nghiệm thu](VAN_HANH_VA_NGHIEM_THU.md) và [92 mục](CHECKLIST_NGHIEM_THU_92_MUC.md).
