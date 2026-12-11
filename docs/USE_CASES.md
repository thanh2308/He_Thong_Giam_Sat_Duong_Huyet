# Use Case và Activity Diagram

## 1. Actor và ranh giới

```mermaid
flowchart LR
  P[Bệnh nhân] --> L([Đăng nhập / đổi mật khẩu])
  D[Bác sĩ] --> L
  N[Chuyên gia dinh dưỡng] --> L
  D --> C([Tạo tài khoản và hồ sơ bệnh nhân])
  D --> U([Cập nhật hồ sơ được phân công])
  N --> U
  P --> G([Ghi glucose của mình])
  D --> G
  P --> H([Xem lịch sử / biểu đồ / cảnh báo])
  D --> H
  N --> H
  P --> M([Nhận khẩu phần và ghi lượng ăn thực tế])
  P --> A([Xác nhận đã xem cảnh báo])
  D --> R([Kết thúc cảnh báo đã xác nhận])
  N --> R
  D --> T([Phê duyệt mục tiêu phiên bản mới])
  N --> T
  ADM[Quản trị viên] --> V([Xem dữ liệu theo quyền quản trị])
```

ADMIN không mặc nhiên có quyền phê duyệt mục tiêu hoặc kết thúc cảnh báo. Mỗi yêu cầu chuyên môn còn phải thỏa phân công chăm sóc; kiểm tra trên Backend, không dựa vào việc ẩn nút ở client.

## 2. UC-01 — Đăng nhập và đổi mật khẩu

**Actor:** mọi tài khoản được cấp. **Tiền điều kiện:** tài khoản tồn tại; API/database hoạt động.

1. Nhập email và mật khẩu.
2. Server kiểm tra giới hạn thử sai, xác minh BCrypt và tạo phiên có thời hạn.
3. Client dùng bearer token để gọi API; Mobile native lưu bằng SecureStore.
4. Khi đổi mật khẩu, nhập mật khẩu hiện tại, mật khẩu mới và xác nhận.
5. Server xác minh mật khẩu cũ, đổi hash và thu hồi mọi phiên của tài khoản.
6. Người dùng đăng nhập lại bằng mật khẩu mới.

**Ngoại lệ:** sai thông tin → 401; quá số lần thử → 429; mật khẩu mới không hợp lệ/mật khẩu hiện tại sai → 400; token hết hạn → 401. **Hậu điều kiện:** chỉ giữ hash mật khẩu/token trong DB; không trả hash cho client. Giới hạn thử sai hiện tính theo tiến trình, chưa chia sẻ giữa nhiều replica.

## 3. UC-02 — Tạo và cập nhật bệnh nhân

**Actor:** bác sĩ tạo hồ sơ; bác sĩ/chuyên gia được phân công cập nhật. **Tiền điều kiện:** đã đăng nhập đúng vai trò.

1. Bác sĩ nhập email, mật khẩu ban đầu, hồ sơ người trưởng thành type 2 và mục tiêu ban đầu.
2. Server kiểm tra khoảng tuổi/thể trạng, email trùng và khoảng mục tiêu.
3. Trong một transaction: tạo user PATIENT, hồ sơ, phân công cho bác sĩ tạo và mục tiêu phiên bản 1.
4. Bác sĩ xem hồ sơ trong danh sách được giao; bàn giao thông tin đăng nhập qua kênh phù hợp.
5. Chuyên viên được phân công có thể cập nhật hồ sơ; hệ thống ghi audit.

**Ngoại lệ:** PATIENT hoặc ADMIN tạo hồ sơ → 403; email trùng → 409; hồ sơ không hợp lệ → 400; truy cập bệnh nhân ngoài phân công → 403. **Hậu điều kiện:** bệnh nhân mới có tài khoản hoạt động, hồ sơ và mục tiêu đã duyệt. Tạo bệnh nhân không đồng nghĩa đã có luồng quên mật khẩu hoặc gửi thư mời tự động.

## 4. UC-03 — Ghi và xem glucose

**Actor:** bệnh nhân sở hữu hồ sơ hoặc chuyên viên được phân quyền.

1. Nhập giá trị, đơn vị, thời gian, bối cảnh, nguồn, chất lượng, triệu chứng và nhu cầu hỗ trợ nếu có.
2. Server kiểm tra quyền, dữ liệu và khóa idempotency.
3. Chuẩn hóa giá trị/thời gian; khóa ghi theo bệnh nhân để xử lý các yêu cầu đồng thời.
4. Lưu reading, áp dụng Alert Engine, liên kết bữa ăn và ghi audit trong transaction.
5. Trả kết quả; client tải lại lịch sử/biểu đồ/cảnh báo.

**Ngoại lệ:** gửi lại cùng key và nội dung → trả bản ghi cũ; cùng key khác nội dung → 409; dữ liệu không hợp lệ → 400; không có quyền → 403. **Hậu điều kiện:** không tạo thêm reading/alert khi retry cùng nội dung. Trường nguồn CGM/SMBG không chứng minh đã tích hợp phần cứng.

## 5. UC-04 — Xử lý cảnh báo

**Actor:** bệnh nhân và chuyên viên được phân công.

1. Reading mới kích hoạt quy tắc độc lập với Nutrition Engine.
2. Cảnh báo được lưu PENDING, kèm reading và phiên bản mục tiêu.
3. Client lấy danh sách; người dùng xác nhận đã xem → ACKNOWLEDGED.
4. Người dùng có thể ghi yêu cầu chuyển tiếp; bản hiện tại chỉ lưu sự kiện này.
5. Bác sĩ/chuyên gia được phân công đánh giá rồi chuyển cảnh báo ACKNOWLEDGED sang RESOLVED.

**Ngoại lệ:** bỏ qua bước xác nhận, trạng thái không hợp lệ hoặc PATIENT/ADMIN tự resolve → từ chối; cảnh báo không thuộc bệnh nhân yêu cầu → 404. **Hậu điều kiện:** đã xem không tự được hiểu là hết nguy cơ. Push, SMS và cuộc gọi vẫn cần dịch vụ thông báo riêng.

## 6. UC-05 — Phê duyệt mục tiêu

**Actor:** bác sĩ/chuyên gia dinh dưỡng được phân công. **Tiền điều kiện:** hồ sơ và mục tiêu hiện tại tồn tại.

1. Xem hồ sơ và phiên bản hiện tại.
2. Nhập khoảng glucose, carbohydrate và năng lượng.
3. Server kiểm tra vai trò, phân công và khoảng giá trị.
4. Khóa hồ sơ, tạo phiên bản tiếp theo, lưu người/thời điểm phê duyệt.

**Ngoại lệ:** bệnh nhân/quản trị viên phê duyệt → 403; khoảng đảo ngược → 400. **Hậu điều kiện:** giữ các phiên bản trước; alert/meal plan cũ giữ target ID cũ.

## 7. UC-06 — Gợi ý khẩu phần và ghi thực tế

**Actor:** bệnh nhân hoặc chuyên viên được phân quyền.

1. Yêu cầu gợi ý; Backend lấy hồ sơ/mục tiêu mới nhất.
2. Từ chối bệnh nền chưa hỗ trợ, chuyển ràng buộc và dị ứng tới engine.
3. Engine lọc dữ liệu, tối ưu lượng thực phẩm và trả tối đa 3 phương án có lý do/nguồn.
4. Người dùng chọn phương án, thay gram và xem tổng dinh dưỡng cập nhật.
5. Xác nhận thời điểm bắt đầu ăn, lượng thực tế và ghi chú.
6. Backend tính lại từ food ID/gram, lưu nhật ký, liên kết các lần đo phù hợp.

**Ngoại lệ:** engine không sẵn sàng → 503; dị ứng không hỗ trợ/dữ liệu thực phẩm thiếu → từ chối gợi ý/tính toán; không có lời giải → danh sách rỗng và lý do; lượng thực tế ngoài mục tiêu vẫn được ghi đúng, có đánh dấu. **Hậu điều kiện:** nhật ký giữ snapshot dinh dưỡng và nguồn; không tin tổng dinh dưỡng do client gửi.

## 8. UC-07 — Phản hồi sau ăn

**Actor:** bệnh nhân, bác sĩ.

1. Ghi bữa và xem mốc đo sau ăn theo kế hoạch.
2. Nhập reading; hệ thống so cửa sổ thời gian chính xác.
3. Hiển thị các reading trước/sau ăn trong nhật ký.
4. Bác sĩ rà soát nhiều bữa trước khi kết luận hoặc thay mục tiêu.

**Ngoại lệ:** chưa có reading phù hợp → hiển thị chưa liên kết; nhiều bữa chồng thời gian → cần rà soát ngữ cảnh. **Hậu điều kiện:** lưu liên kết phục vụ theo dõi; không suy ra quan hệ nhân quả từ một bữa.

## 9. Activity Diagram — Đo glucose

```mermaid
flowchart TD
  S([Bắt đầu]) --> L[Đăng nhập và chọn hồ sơ]
  L --> I[Nhập reading + idempotency key]
  I --> V{Có quyền và dữ liệu hợp lệ?}
  V -- Không --> E[Trả lỗi cụ thể]
  E --> I
  V -- Có --> K{Key đã tồn tại?}
  K -- Có --> Q{Nội dung giống nhau?}
  Q -- Có --> O[Trả reading đã lưu]
  Q -- Không --> C[409 xung đột]
  K -- Không --> W[Lưu reading trong transaction]
  W --> R[Đánh giá chất lượng, tình trạng và mục tiêu]
  R --> A{Cần cảnh báo?}
  A -- Có --> P[Lưu sự kiện cảnh báo]
  A -- Không --> M[Liên kết bữa ăn và audit]
  P --> M
  M --> B[Cập nhật lịch sử, biểu đồ và cảnh báo]
  O --> F([Kết thúc])
  C --> F
  B --> F
```

## 10. Activity Diagram — Khẩu phần

```mermaid
flowchart TD
  S([Yêu cầu bữa ăn]) --> P[Lấy hồ sơ và mục tiêu đã duyệt]
  P --> V{Bệnh nền và dị ứng được hỗ trợ?}
  V -- Không --> E[Thông báo cần chuyên gia rà soát]
  V -- Có --> F[Lọc món và kiểm tra nguồn]
  F --> C[Tối ưu lượng thực phẩm bằng CP-SAT]
  C --> Q{Có lời giải?}
  Q -- Không --> N[Trả không có phương án]
  Q -- Có --> R[Hiển thị tối đa 3 lựa chọn]
  R --> I[Chỉnh gram và xác nhận đã ăn]
  I --> T[Server tính lại dinh dưỡng]
  T --> D[Lưu nhật ký và mốc nhắc đo]
  D --> G[Ghi glucose trước/sau ăn]
  G --> M[Liên kết theo thời gian và hiển thị phản hồi]
  M --> Z([Kết thúc])
  E --> Z
  N --> Z
```

## 11. Activity Diagram — Vòng đời cảnh báo

```mermaid
flowchart TD
  S([Reading mới]) --> R[Áp dụng Alert Engine]
  R --> P[PENDING]
  P --> D[DELIVERED nếu có ghi nhận nhận]
  P --> A[ACKNOWLEDGED]
  D --> A
  A --> C{Chuyên viên được phân công xác nhận kết thúc?}
  C -- Chưa --> W[Giữ cảnh báo đang theo dõi]
  W --> C
  C -- Có --> F[RESOLVED + người/thời điểm xử lý]
```

Trạng thái DELIVERED là khả năng của API; bản polling hiện tại chưa có bằng chứng vận chuyển push. Không trình bày sơ đồ như đã có tích hợp FCM.

## Bổ sung kỹ thuật ngày 04/11/2026

### Luồng bổ sung

- Bệnh nhân áp dụng bộ lọc → chọn xuất trang/toàn bộ → tải CSV hoặc thu hẹp bộ lọc nếu quá 10.000.
- Native ghi reading vào SecureStore → gửi bằng key cố định → xóa sau thành công; lỗi giữ hàng đợi để thử lại/đối chiếu.
- Quản trị tạo food version DRAFT → đối chiếu nguồn → ghi review → SOURCE_REVIEWED; kế hoạch cũ giữ snapshot.
- Người dùng cấp quyền notification → đăng ký thiết bị/lập lịch nhắc; worker lưu ticket/receipt riêng, không tự resolve alert.

Xem [nghiệm thu 92 mục](CHECKLIST_NGHIEM_THU_92_MUC.md) và [vận hành](VAN_HANH_VA_NGHIEM_THU.md).
