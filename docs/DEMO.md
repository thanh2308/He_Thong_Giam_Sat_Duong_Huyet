# Kịch bản demo và bàn giao GlucoCare

Phạm vi: bản đồ án local gồm Web bác sĩ/bệnh nhân/quản trị, Mobile bệnh nhân, Backend và Nutrition Engine. Dữ liệu trình diễn là giả lập. Hướng dẫn gồm chuẩn bị, thao tác, kết quả mong đợi và kiểm tra lại.

## 1. Chuẩn bị

Cần Node.js 22+ (hoặc 20.19+), JDK 17+, Maven 3.9+ và Python 3.12. Cài dependencies theo [README](../README.md). Mở ba terminal từ thư mục gốc, hoặc chạy các task VS Code tương ứng:

```powershell
# Terminal 1 — GlucoCare: Nutrition
cd nutrition-engine
./.venv/Scripts/python.exe -m uvicorn main:app --host 0.0.0.0 --port 8001
```

```powershell
# Terminal 2 — GlucoCare: Backend local
powershell.exe -NoProfile -ExecutionPolicy Bypass -File scripts/maven.ps1 -f backend/pom.xml spring-boot:run -Dspring-boot.run.profiles=local
```

```powershell
# Terminal 3 — GlucoCare: Web
npm.cmd --prefix doctor-web run dev
```

| Thành phần | Địa chỉ / dấu hiệu sẵn sàng |
|---|---|
| Web | http://localhost:5173 — trang đăng nhập |
| Backend | http://localhost:8088/actuator/health — status UP |
| Nutrition | http://localhost:8001/health — status ok |
| Swagger | http://localhost:8088/swagger-ui/index.html |

Local dùng H2 lưu bền trong thư mục chạy Backend, không cần Docker. Không xóa database để làm sạch demo. Biến trong `.env` được Compose đọc, **không tự áp dụng** cho terminal local; đặt bằng `$env:TEN_BIEN='gia-tri'` trước khi khởi động. Dùng `npm.cmd` tránh PowerShell chặn `npm.ps1`.

Mobile: sao chép [cấu hình mẫu](../mobile-app/.env.example), đặt `EXPO_PUBLIC_API_URL` theo IP LAN máy chạy Backend, chạy `npm.cmd --prefix mobile-app start`. Android Emulator dùng `http://10.0.2.2:8088/api/v1`; điện thoại thật dùng IP LAN, không dùng localhost. Mobile dành cho bệnh nhân; export Web không thay thế kiểm tra native.

## 2. Tài khoản

| Email | Vai trò / dữ liệu ban đầu |
|---|---|
| doctor@glucocare.vn | Bác sĩ, được giao A/B |
| patient.a@glucocare.vn | Nguyễn Văn An, carb 40–65g/bữa |
| patient.b@glucocare.vn | Trần Thị Bình, carb 30–50g/bữa, dị ứng soy |
| admin@glucocare.vn | Quản trị tài khoản, phân công và audit |

Mật khẩu profile local mặc định `Demo@123456`, ghi đè bằng `DEMO_PASSWORD`. Bác sĩ/bệnh nhân chỉ seed khi DB rỗng và demo bật; quản trị demo được bootstrap nếu chưa có ADMIN. Đổi biến mật khẩu không đổi hash đã lưu. Không đổi mật khẩu tài khoản dùng chung trong demo; dùng tài khoản mới ở bước 12–13.

Trước trình diễn, kiểm tra mục tiêu/dị ứng A/B vẫn đúng bảng. Nếu đã sửa ở buổi trước, bác sĩ cập nhật lại bằng giao diện và phê duyệt phiên bản mới, không xóa database.

## 3. Demo xuyên suốt (15–20 phút)

### Bước 1 — Đăng nhập

Đăng nhập A trên Web hoặc Mobile. Kiểm tra nhãn **DỮ LIỆU GIẢ LẬP**, tên Nguyễn Văn An và mục tiêu hiện tại. A chỉ xem hồ sơ của mình, không được sửa hồ sơ chuyên môn hoặc phê duyệt mục tiêu.

### Bước 2 — Glucose và đơn vị

Web → **Lịch sử đo**: ghi 112 mg/dL, **Trước ăn**, nguồn **Nhập thủ công**, chất lượng **Hợp lệ**. Kiểm tra bản ghi có nguồn MANUAL. Thêm 6.1 mmol/L ở thời điểm khác: chuẩn hóa **109.9 mg/dL**, giữ đơn vị gốc trong API. Thử lọc nguồn/thời gian, phân trang và xuất CSV.

### Bước 3 — Khẩu phần và số gram

**Dinh dưỡng → Gợi ý 3 phương án**. Mỗi phương án thỏa mục tiêu A. Chọn một phương án, thay gram một món (ví dụ cơm lên 150g): tổng carb/kcal/protein/chất xơ đổi ngay. Nếu vượt mục tiêu, giao diện báo rõ nhưng vẫn lưu đúng lượng thực tế đã ăn. Backend tính lại từ food ID/gram, không tin tổng từ trình duyệt.

### Bước 4 — Bữa ăn demo

Bấm **Đặt giờ demo: 2 giờ 30 phút trước**, nhập ghi chú “Bữa ăn giả lập buổi bảo vệ”, rồi **Xác nhận đã ăn**. Nhật ký có giờ bắt đầu, dinh dưỡng tính lại và mốc nhắc đo. Nút đặt giờ chỉ hiện khi demo bật.

### Bước 5 — Start / Pause / Tiếp tục

**Tổng quan → Glucose Simulator → Sau bữa ăn**. Trong **Liên kết với bữa ăn demo**, chọn đúng bữa vừa lưu. Start, chờ ít nhất một điểm rồi Pause; tiến độ dừng sau khi request đang gửi hoàn tất. Bấm **Tiếp tục** để phát nốt, không bỏ điểm hoặc tạo trùng.

Mỗi tick chờ 1,5 giây sau lần xử lý trước, ứng với 30 phút mô phỏng. Chờ **6/6** trước khi chuyển tab. Rời Tổng quan, đổi bệnh nhân hoặc đăng xuất dừng bộ phát; request đã gửi vẫn có thể được ghi nhận.

| Điểm | mg/dL | So với bắt đầu ăn | Liên kết |
|---|---|---|---|
| 0 | 112 | 0 phút | BEFORE |
| 1 | 125 | +30 phút | Không |
| 2 | 158 | +60 phút | AFTER |
| 3 | 174 | +90 phút | AFTER |
| 4 | 151 | +120 phút | AFTER |
| 5 | 128 | +150 phút | Không |

Khi chọn bữa, mốc kết thúc mô phỏng = bắt đầu ăn +150 phút, tránh lệch do thao tác chậm. Chỉ bữa đã bắt đầu ít nhất 150 phút mới hiện để chọn. Không chọn bữa thì dùng 150 phút trước lúc Start.

### Bước 6 — Phản hồi sau ăn

**Dinh dưỡng → Nhật ký ăn & phản hồi glucose**: bữa đã chọn có điểm trước ăn 112 và các điểm sau ăn 158/174/151. Có thể có thêm lần đo nhập tay trong cửa sổ hợp lệ. Không kết luận nhân quả từ một bữa. Tránh tạo nhiều bữa trùng thời gian vì reading mới ưu tiên bữa gần nhất phù hợp.

### Bước 7 — Hai mức cảnh báo

Tổng quan → **Hạ mức 1 · 65 mg/dL**, Start, chờ **1/1**. Đổi **Hạ mức 2 · 48 mg/dL**, Start, chờ **1/1**. Cảnh báo có LOW_LEVEL_1 và LOW_LEVEL_2. Timestamp quá khứ nên thông báo yêu cầu kiểm tra tình trạng hiện tại; không mô tả simulator thành CGM.

### Bước 8 — Xác nhận và chuyển tiếp

**Cảnh báo → Tôi đã xem**: thành ACKNOWLEDGED, vẫn còn theo dõi, không tự RESOLVED. **Ghi yêu cầu chuyển tiếp** lưu thời điểm và đổi nhãn nút; **không gửi SMS/cuộc gọi**. Bệnh nhân không có nút kết thúc theo dõi.

### Bước 9 — Bác sĩ và phiên bản mục tiêu

Đăng xuất A, đăng nhập bác sĩ, chọn A. Xem lịch sử/bữa ăn/cảnh báo; kết thúc cảnh báo đã xác nhận thành RESOLVED. **Hồ sơ & mục tiêu**: phê duyệt mục tiêu hợp lệ, phiên bản tăng 1, dữ liệu cũ được giữ. Giữ hoặc đưa A về carb 40–65g nếu còn dùng kịch bản tiếp theo.

### Bước 10 — Cá nhân hóa bệnh nhân B

Chọn B, kiểm tra carb 30–50g và dị ứng soy. Tạo 3 phương án: thỏa mục tiêu B, không có món chứa soy như đậu phụ. Bệnh nền/dị ứng chưa hỗ trợ làm engine từ chối gợi ý, không tự suy đoán quy tắc.

### Bước 11 — Quyền API và tắt demo

Token A gọi hồ sơ/readings/alerts/meal-logs của B trả **403**; không token trả **401**. [HTTP smoke](../scripts/smoke.mjs) kiểm tra tự động trên fixture riêng.

JUnit DisabledDemoTest kiểm tra POST simulator và DELETE Reset trả **404** khi demo tắt, dù token hợp lệ. Nếu thử thủ công: đặt `$env:DEMO_ENABLED='false'`, khởi động lại Backend. Local tôn trọng biến này. Xóa biến hoặc đặt true rồi khởi động lại để về demo; tắt demo không xóa tài khoản/dữ liệu đã seed. Chỉ ẩn nút trên Web không phải bằng chứng API đã chặn.

### Bước 12 — Tạo/cập nhật bệnh nhân

Bác sĩ → **Hồ sơ & mục tiêu → Tạo bệnh nhân & phê duyệt mục tiêu ban đầu**. Dùng email mới, mật khẩu ít nhất 10 ký tự, hồ sơ người trưởng thành và mục tiêu hợp lệ. Người mới xuất hiện và được chọn trong danh sách bác sĩ tạo, mục tiêu phiên bản 1. Cập nhật cân nặng/dị ứng và đối chiếu sau lưu.

### Bước 13 — Đổi mật khẩu, thu hồi phiên

Đăng nhập tài khoản mới ở hai cửa sổ/thiết bị: chỉ xem được hồ sơ của mình. Đổi mật khẩu ở **Hồ sơ** Web/Mobile: quay về đăng nhập; phiên cửa sổ kia bị từ chối ở lần gọi API tiếp theo (polling khoảng 15 giây). Đăng nhập lại bằng mật khẩu mới. Không đổi tài khoản A/B dùng chung.

### Bước 14 — Quản trị và audit

Đăng nhập ADMIN → **Quản trị hệ thống**. Tạo chuyên viên bằng email giả lập mới, thêm/gỡ phân công A để chứng minh cấp/thu hồi quyền. Khóa chuyên viên: thu hồi phiên cũ; mở lại cần đăng nhập mới. Xem audit. ADMIN không có quyền chuyên môn để duyệt mục tiêu hoặc kết thúc cảnh báo. Chi tiết [quản trị và lịch sử](ADMIN_AND_HISTORY.md).

### Bước 15 — Reset cho lần sau

Chọn đúng bệnh nhân, Pause và chờ request hoàn tất rồi **Reset**. Chỉ lần đo SIMULATOR, cảnh báo và liên kết của chúng bị xóa; MANUAL/SMBG/CGM, nhật ký ăn và dữ liệu bệnh nhân khác được giữ. Nếu đã rời Tổng quan và muốn phát lại cùng bữa với cùng timestamp, Reset trước để tránh xung đột bản ghi có sẵn. Reset không xóa hồ sơ hoặc toàn database.

## 4. Kiểm thử trước bàn giao

Tại thư mục gốc, sau khi cài dependencies:

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File scripts/maven.ps1 -f backend/pom.xml test
npm.cmd --prefix doctor-web run build
npm.cmd --prefix mobile-app run typecheck
./nutrition-engine/.venv/Scripts/python.exe -m pytest nutrition-engine/test_engine.py -q -p no:cacheprovider
./doctor-web/node_modules/.bin/tsc.cmd doctor-web/src/simulator.ts --target ES2022 --module commonjs --outDir .cache/demo-tests --skipLibCheck
node --test scripts/test-simulator.mjs
./doctor-web/node_modules/.bin/tsc.cmd shared/session-store.ts --target ES2022 --module commonjs --outDir .cache/auth-tests --skipLibCheck
node --test scripts/test-session-store.mjs
```

Khi Backend và Nutrition đang chạy, chỉ trên database demo:

```powershell
node scripts/smoke.mjs
node scripts/admin-smoke.mjs
node scripts/check-openapi.mjs
```

Smoke tạo tài khoản/bản ghi giả lập riêng, giữ lại để đối chiếu, không sửa mật khẩu demo chung. API mặc định localhost:8088/api/v1, ghi đè bằng API_URL; nếu đổi mật khẩu seed, đặt DEMO_PASSWORD tương ứng. Kết quả và phạm vi bằng chứng ở [TEST_REPORT](TEST_REPORT.md); build đạt không chứng nhận toàn bộ UI/native.

## 5. Khắc phục nhanh

| Hiện tượng | Kiểm tra / xử lý |
|---|---|
| Không đăng nhập được | Health Backend, demo bật, mật khẩu đã seed; .env không tự vào terminal local |
| Dinh dưỡng không sẵn sàng | Health 8001 và NUTRITION_URL; glucose/cảnh báo hoạt động độc lập |
| Simulator báo trùng | Reset đúng bệnh nhân trước khi phát lại cùng bữa ở phiên mới |
| Không có glucose sau ăn | Chọn đúng bữa, chờ 6/6; cửa sổ AFTER là +60 đến +120 phút |
| Pause còn tăng một điểm | Request đang gửi hoàn tất, không phát điểm tiếp theo |
| Mất mạng | Chờ request kết thúc rồi Tiếp tục, giữ khóa chống trùng điểm chưa xác nhận |
| PowerShell chặn script | Dùng npm.cmd và powershell.exe -ExecutionPolicy Bypass -File như trên |
| Maven lỗi repository | Dùng tài khoản có quyền Maven cache; không kết luận là lỗi nghiệp vụ |
| Docker thiếu dung lượng | Dùng local H2; không tự xóa volume để giải phóng dung lượng |

## 6. Giới hạn khi bảo vệ

- Dataset nhỏ tham khảo USDA SR Legacy, chưa chuyên gia kiểm duyệt. Carb khả dụng = carbohydrate tổng trừ chất xơ, không suy từ ảnh/GI.
- Mục tiêu seed là giả lập, không phải đơn điều trị. Không tự đổi thuốc/insulin theo ứng dụng.
- Nhắc đo chỉ là mốc trong nhật ký; chưa có push nền/FCM, SMS/cuộc gọi thật hoặc offline queue.
- Chưa kết nối CGM, AI/XGBoost hoặc phân tích nhân quả; không báo cáo MAE/RMSE hay hiệu quả lâm sàng khi chưa nghiên cứu.
- **Đã có** khóa/mở tài khoản và quản lý phân công. **Chưa có** quên mật khẩu qua email, Figma, audit chống sửa bất biến và backup/restore tự động.
- Native Android/iOS, toàn stack Docker và CI remote chỉ được coi đạt khi có bằng chứng; xem [checklist](TONG_HOP_CONG_VIEC_CHECKLIST.md).

## 7. Nội dung báo cáo và bàn giao

1. Tổng quan, mục tiêu và giới hạn.
2. Cơ sở glucose, cảnh báo, carbohydrate và nguồn dữ liệu.
3. [SRS](SRS.md), [Use Case/Activity](USE_CASES.md), [kiến trúc/ERD/sequence](ARCHITECTURE.md).
4. Backend/API, Web, Mobile, CP-SAT và vòng phản hồi sau ăn.
5. [Kiểm thử](TEST_REPORT.md), bằng chứng chạy và phần chưa kiểm chứng.
6. Demo theo 15 bước, kết luận và hướng mở rộng.

Bàn giao mã nguồn, cấu hình mẫu và hướng dẫn/test report; không commit token/secrets. Ảnh tham khảo tại [images](images/).
