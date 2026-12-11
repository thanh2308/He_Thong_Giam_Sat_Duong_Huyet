# TỔNG HỢP CÔNG VIỆC VÀ CHECKLIST HOÀN THÀNH

**Dự án:** GlucoCare — Hệ thống giám sát đường huyết, cảnh báo bất thường và gợi ý khẩu phần cá nhân hóa.  
**Ngày cập nhật:** 04/11/2026.  
**Căn cứ:** tài liệu Flow_He_Thong_Giam_Sat_Duong_Huyet_A_Z do người dùng cung cấp; bộ KLTN/Leafy tham khảo; mã nguồn và kết quả thực hiện trong project hiện tại.

**Đợt 04/11:** bảng chi tiết dưới đây giữ bối cảnh các đợt trước. Trạng thái mới theo từng mã PDF, bằng chứng và phần còn lại tại [nghiệm thu 92 mục](CHECKLIST_NGHIEM_THU_92_MUC.md).

## 1. Cách đọc trạng thái

- `[x]`: Đã thực hiện trong phạm vi mô tả. Nếu chỉ là viết mã/cấu hình, dòng công việc sẽ nói rõ điều đó.
- `[ ] CHƯA LÀM`: Còn thiếu chức năng hoặc sản phẩm bàn giao.
- `[ ] CẦN KIỂM CHỨNG`: Đã có mã/cấu hình hoặc đã kiểm tra một phần, nhưng chưa đủ bằng chứng để nghiệm thu toàn bộ.
- `[ ] CẦN SỬA`: Điểm cần xử lý hoặc rà soát thêm trước khi chốt bản cuối.

**Cập nhật sau khi tiếp tục:** đã bổ sung quản lý hồ sơ, đổi mật khẩu, biểu đồ/ngày giờ Mobile, Use Case và kiểm thử H2/PostgreSQL/Nginx. Ngày 02/11 đã build/chạy toàn Compose, kiểm thử Nginx container, 13 nhóm smoke và 6 nhóm quản trị cả trực tiếp lẫn qua proxy; Postman đạt 24 request/25 assertion. Xem [báo cáo kiểm thử mục 9](TEST_REPORT.md#9-hoàn-tất-kiểm-thử-compose--02112026).

**Đợt hoàn thiện demo:** đã sửa simulator khi Pause/request đến muộn, giữ khóa chống trùng khi thử lại, thêm chọn bữa và đặt giờ demo nhanh; local tôn trọng DEMO_ENABLED. Backend 37 test H2 đạt đợt 31/10; ngày 02/11 bộ 37 test đạt khi cấu hình tích hợp dùng PostgreSQL riêng. Simulator 7 test và session 3 test chạy lại đạt. [Kịch bản demo](DEMO.md) có đủ 15 bước và tiêu chí đối chiếu. Chưa chứng nhận native.

## 2. Tóm tắt tình trạng

| Hạng mục | Tình trạng hiện tại | Phần còn lại chính |
|---|---|---|
| Phân tích, thiết kế | Có SRS, kiến trúc, ERD, data dictionary, Use Case và Activity/sequence diagram | Figma và báo cáo đồ án hoàn chỉnh |
| Backend | 37 JUnit đạt trên H2 (31/10) và cấu hình PostgreSQL (02/11); DB test riêng | Quên mật khẩu/thư mời và quản trị thực phẩm |
| Web | Đã build, thao tác dinh dưỡng và tạo/cập nhật bệnh nhân | Kiểm tra toàn bộ màn hình, responsive và các tình huống lỗi |
| Mobile | Có biểu đồ, chọn ngày/giờ và đổi mật khẩu; typecheck/export Web đạt | Chạy Android/iOS, kiểm tra SecureStore và các luồng trên thiết bị |
| Cảnh báo | Có bộ quy tắc, lưu sự kiện và trạng thái xử lý | FCM, nhắc nền, chuyển tiếp thật, kiểm thử mất mạng |
| Dinh dưỡng | Có FastAPI + OR-Tools, tính gram, loại dị ứng và 3 phương án | Kiểm duyệt nguồn, mở rộng thực phẩm, ràng buộc bệnh nền/sở thích |
| Demo | Có A/B, bác sĩ, quản trị; 7 test điều khiển và 13 nhóm HTTP đạt; UI Start/Pause/tiếp tục, đặt giờ, gram và liên kết bữa đã kiểm chứng; hướng dẫn 15 bước | Reset UI, responsive và thiết bị native |
| Vận hành | Toàn Compose, Nginx container, network và HTTP xuyên stack đã đạt (02/11) | CI remote chưa chạy; triển khai/HTTPS/backup chưa xác nhận |
| Bàn giao | Có hướng dẫn, tài liệu kỹ thuật, Use Case và báo cáo test | Báo cáo đồ án, slide và bản Mobile đóng gói |

Không quy đổi thành phần trăm hoàn thành: các mục có mức độ quan trọng và khối lượng khác nhau. Bản hiện tại có chức năng lõi phục vụ demo local, chưa đủ cơ sở để xác nhận hoàn tất toàn bộ Flow A–Z hoặc sẵn sàng vận hành với bệnh nhân thật.

## 3. Checklist chi tiết theo Flow A–Z

### 3.1. Phân tích yêu cầu và giới hạn đề tài

- [x] Xác định ba luồng lõi: glucose, cảnh báo, khẩu phần và phản hồi sau ăn.
- [x] Xác định actor bệnh nhân, bác sĩ, chuyên gia dinh dưỡng và quản trị viên trong mô hình quyền.
- [x] Viết yêu cầu, quy tắc, giới hạn và tiêu chí nghiệm thu trong [SRS](SRS.md).
- [x] Nêu rõ dữ liệu giả lập, phạm vi đồ án và giới hạn sử dụng.
- [x] Đối chiếu bộ KLTN/Leafy; xây dựng nghiệp vụ y tế riêng thay cho nghiệp vụ cây trồng.
- [x] Có đặc tả Use Case, tiền điều kiện, luồng chính, ngoại lệ và hậu điều kiện trong [USE_CASES.md](USE_CASES.md).
- [ ] CẦN KIỂM CHỨNG: Chốt phạm vi nghiệm thu cuối với giảng viên; xác định hạng mục bắt buộc và hạng mục mở rộng.

### 3.2. Chuẩn hóa dữ liệu và cơ sở chuyên môn

- [x] Có dữ liệu glucose gồm giá trị, đơn vị gốc, thời điểm, bối cảnh, nguồn và chất lượng.
- [x] Có chuẩn hóa mmol/L sang mg/dL và giữ giá trị gốc.
- [x] Có dữ liệu hồ sơ, thuốc, bệnh nền, dị ứng và mục tiêu cá nhân trong schema/demo.
- [x] Có thông tin món ăn theo 100g, cách chế biến, dị ứng và mô tả nguồn trong [foods.json](../nutrition-engine/foods.json).
- [x] Có data dictionary trong [tài liệu kiến trúc](ARCHITECTURE.md).
- [ ] CHƯA LÀM: Chuyên gia kiểm duyệt quy tắc cảnh báo, hướng dẫn hiển thị và mục tiêu dinh dưỡng.
- [ ] CHƯA LÀM: Đối chiếu từng thực phẩm với bản ghi nguồn cụ thể; bổ sung mã nguồn, ngày truy xuất và quy ước carbohydrate.
- [ ] CHƯA LÀM: Mở rộng thực phẩm/món Việt Nam và biến thể chế biến có dữ liệu đáng tin cậy.
- [ ] CHƯA LÀM: Dữ liệu GI/biến thể độ chín có nguồn kiểm chứng nếu đưa vào phạm vi đề tài.

### 3.3. Nghiệp vụ và UI/UX

- [x] Có sơ đồ kiến trúc, ERD và sequence diagram luồng đo trong [ARCHITECTURE.md](ARCHITECTURE.md).
- [x] Có giao diện Web với hệ thống màu, bố cục, trạng thái tải/lỗi/rỗng cơ bản.
- [x] Có giao diện Mobile bệnh nhân bằng React Native/Expo.
- [x] Lưu ảnh minh họa [đăng nhập](images/login.png) và [dinh dưỡng](images/nutrition.png).
- [x] Có sơ đồ actor/use case và Activity Diagram cho đo, ăn uống, cảnh báo; phê duyệt mục tiêu được đặc tả trong [USE_CASES.md](USE_CASES.md).
- [ ] CHƯA LÀM: File Figma và prototype liên kết toàn bộ luồng.
- [ ] CẦN KIỂM CHỨNG: Hiển thị trên màn nhỏ, tablet, bàn phím, khả năng tiếp cận và thông báo lỗi tại từng trường.

### 3.4. Khởi tạo và tổ chức project

- [x] Có [Backend Spring Boot](../backend/), [Web React/Vite](../doctor-web/), [Mobile Expo](../mobile-app/) và [Nutrition Engine](../nutrition-engine/).
- [x] Có [client/type dùng chung](../shared/client.ts).
- [x] Có cấu hình môi trường mẫu, bỏ qua secrets/dependencies/build bằng Git ignore.
- [x] Có [task VS Code](../.vscode/tasks.json) và [script tìm Maven trên Windows](../scripts/maven.ps1).
- [x] Có [hướng dẫn cài đặt và chạy](../README.md).
- [ ] CẦN KIỂM CHỨNG: Cài mới từ checkout sạch trên máy khác chỉ bằng hướng dẫn bàn giao.
- [x] Đã chạy lại kiểm thử và đóng gói JAR mới; xử lý khóa file JAR trên Windows bằng cách dừng đúng Backend của project trước khi package.

### 3.5. Database và migration

- [x] Có [Flyway migration khởi tạo](../backend/src/main/resources/db/migration/V1__initial_schema.sql).
- [x] Có bảng users, sessions, hồ sơ, phân công chăm sóc, mục tiêu có phiên bản, readings, alerts, kế hoạch ăn, nhật ký, liên kết và audit.
- [x] Có khóa ngoại và ràng buộc chống trùng patient/idempotency key.
- [x] Đã chạy migration và các luồng chính trên H2 local.
- [x] Có cấu hình PostgreSQL cho môi trường chính và Compose.
- [x] Đã chạy migration và 34 JUnit trên PostgreSQL 16 thật trong database test riêng. Kiểm thử HTTP toàn stack qua Compose vẫn chờ môi trường Docker.
- [x] Chuẩn hóa timestamp JDBC về UTC bằng [DatabaseConfig](../backend/src/main/java/vn/glucocare/DatabaseConfig.java), so sánh retry theo instant; đã kiểm thử trên H2 và PostgreSQL.
- [ ] CHƯA LÀM: Catalog foods/food_variants/food_sources trong database như mô hình đề xuất; hiện thực phẩm nằm trong JSON, kế hoạch/nhật ký lưu snapshot.
- [ ] CHƯA LÀM: Chuẩn hóa patient_conditions và các dòng meal item thành bảng riêng nếu yêu cầu nghiệm thu cần đúng mô hình đề xuất.
- [ ] CHƯA LÀM: Quy trình sao lưu/khôi phục và kiểm thử mất dữ liệu.

### 3.6. Backend, xác thực và hồ sơ

- [x] Có đăng nhập, đăng xuất, lấy người dùng hiện tại và phiên hết hạn.
- [x] Dùng BCrypt cho mật khẩu; token ngẫu nhiên, lưu hash token trong database.
- [x] Có kiểm tra quyền theo bệnh nhân sở hữu hoặc bệnh nhân được phân công.
- [x] Có kiểm thử truy cập trái quyền giữa bệnh nhân A/B.
- [x] Có API xem hồ sơ và phê duyệt mục tiêu; giữ lịch sử phiên bản và người phê duyệt.
- [x] Có Bean Validation, xử lý lỗi và cấu hình Swagger/OpenAPI.
- [x] Có ghi audit cho các hoạt động nghiệp vụ chính.
- [x] Bác sĩ tạo tài khoản bệnh nhân trên Web; có đổi mật khẩu Web/Mobile và thu hồi mọi phiên. [PatientController](../backend/src/main/java/vn/glucocare/PatientController.java) có kiểm thử quyền và validation.
- [x] ADMIN tạo tài khoản DOCTOR/NUTRITIONIST, khóa/mở tài khoản, thu hồi phiên và xem audit trên Web/API; có bootstrap quản trị ban đầu và [hướng dẫn quản trị](ADMIN_AND_HISTORY.md).
- [ ] CHƯA LÀM: Quên mật khẩu/thư mời qua kênh liên lạc thật và khôi phục quản trị bị mất quyền.
- [x] Có tạo/cập nhật hồ sơ, thuốc, bệnh nền, dị ứng; bác sĩ tạo được tự phân công. Đã kiểm thử API và thao tác tạo/cập nhật trên trình duyệt.
- [x] Có giao diện/API thêm/gỡ phân công; tìm chuyên viên theo tên/email trên server. Test xác nhận cấp và thu hồi quyền truy cập bệnh nhân.
- [x] Đã thêm test ADMIN không được resolve và NUTRITIONIST được phân công có thể resolve. Các luồng quản trị chưa triển khai vẫn cần kiểm thử khi bổ sung.
- [x] Quyền resolve chỉ cho DOCTOR/NUTRITIONIST được phân quyền; test từ chối ADMIN/PATIENT đã đạt.
- [x] Đã sửa cửa sổ thử sai sau 15 phút, có kiểm thử clock xác định. Giới hạn vẫn theo tiến trình.
- [ ] CHƯA LÀM: Rate limit dùng chung giữa nhiều replica.
- [ ] CẦN KIỂM CHỨNG: Swagger thực tế và đầy đủ mô tả lỗi/ví dụ cho từng endpoint.

### 3.7. Glucose API và thống kê

- [x] Có API ghi glucose, lấy lịch sử và hiển thị biểu đồ Web.
- [x] Kiểm tra giá trị, đơn vị, thời gian, bối cảnh, nguồn và chất lượng.
- [x] Có giữ đơn vị gốc và chuẩn hóa mg/dL.
- [x] Có cơ chế idempotency và chặn bản ghi trùng cơ bản.
- [x] Web hiển thị tỷ lệ bản ghi nằm trong mục tiêu; ghi rõ đây không phải CGM time-in-range.
- [x] Có xuất CSV lịch sử đo trên Web.
- [x] So sánh đủ trường reading khi retry, gồm triệu chứng/nhu cầu hỗ trợ và đơn vị gốc; có test xung đột và timestamp khác múi giờ nhưng cùng instant.
- [x] Có khóa ghi theo bệnh nhân; test hai request cùng key đồng thời chỉ tạo một reading và một alert đã đạt trên cả hai DB.
- [ ] CẦN KIỂM CHỨNG: Mở rộng kiểm thử dữ liệu không hữu hạn và toàn bộ biên giá trị; mã hiện đã chặn số không hữu hạn.
- [x] Có API phân trang, lọc thời gian/bối cảnh/nguồn và thống kê toàn bộ kết quả lọc. Web dùng API mới; giữ API danh sách cũ cho Mobile/dashboard.
- [ ] CHƯA LÀM: Tích hợp thiết bị SMBG/CGM thật; việc có trường source chưa phải kết nối thiết bị.

### 3.8. Alert Engine và thông báo

- [x] Có [bộ quy tắc độc lập](../backend/src/main/java/vn/glucocare/AlertRules.java) với engine dinh dưỡng/AI.
- [x] Có phân biệt các tình huống demo 65, 48 và 190 mg/dL sau ăn.
- [x] Có xử lý dữ liệu nghi vấn, yêu cầu người hỗ trợ và bản ghi quá khứ.
- [x] Có lưu sự kiện, mục tiêu được áp dụng và các trạng thái PENDING/DELIVERED/ACKNOWLEDGED/RESOLVED.
- [x] Xác nhận đã xem không tự kết thúc cảnh báo; đã kiểm thử bệnh nhân không tự resolve.
- [x] Có ghi timestamp yêu cầu chuyển tiếp.
- [x] Web/Mobile có polling dữ liệu và hiển thị cảnh báo trong ứng dụng.
- [ ] CHƯA LÀM: Firebase Cloud Messaging, đăng ký token thiết bị, push khi app chạy nền/đóng.
- [ ] CHƯA LÀM: Gửi chuyển tiếp thật đến người chăm sóc/bác sĩ qua kênh được chọn.
- [ ] CHƯA LÀM: Xác nhận vận chuyển thông báo, retry, theo dõi thất bại và chống gửi lặp.
- [ ] CHƯA LÀM: Cơ chế mất mạng/offline queue và đồng bộ lại có kiểm soát trùng.
- [x] NutritionOutageTest dùng kết nối thực thất bại: gợi ý trả 503, vẫn lưu glucose và tạo cảnh báo. Đạt trên H2/PostgreSQL.
- [ ] CẦN KIỂM CHỨNG: Đo độ trễ, tỷ lệ phát hiện và tỷ lệ cảnh báo sai trên tập kịch bản có nhãn.

### 3.9. Nutrition Recommendation Engine

- [x] Có [FastAPI + OR-Tools CP-SAT](../nutrition-engine/main.py).
- [x] Lấy khoảng carb/kcal từ mục tiêu bệnh nhân đã duyệt.
- [x] Lọc thực phẩm theo dị ứng hỗ trợ; từ chối dị ứng chưa có quy tắc.
- [x] Từ chối tạo gợi ý cho hồ sơ có bệnh nền chưa được engine hỗ trợ.
- [x] Tối ưu gram, kiểm tra ràng buộc và trả tối đa 3 phương án có lý do.
- [x] Có trả kết quả rỗng rõ ràng khi không có phương án; không tạo số liệu thay thế.
- [x] Tính lại dinh dưỡng khi đổi gram; Backend tính lại từ food ID/gram khi ghi nhật ký.
- [x] Không cộng GI từng món thành GI bữa ăn.
- [x] Đã kiểm thử các phương án cho A/B và loại đậu nành của B.
- [ ] CHƯA LÀM: Tối ưu thêm sở thích, đa dạng bữa ăn, ngân sách và các ràng buộc bệnh nền đã được chuyên gia xác nhận.
- [ ] CHƯA LÀM: Giao diện quản trị dữ liệu thực phẩm và duyệt nguồn.
- [ ] CẦN KIỂM CHỨNG: Sai số làm tròn, biên gram, bữa chỉ có một món, và thời gian tối ưu khi dữ liệu lớn.
- [ ] CHƯA LÀM: Kiểm duyệt chuyên môn cho dataset và các tham số cố định của bộ tối ưu.

### 3.10. Bữa ăn và vòng phản hồi sau ăn

- [x] Có chọn khẩu phần và thay đổi lượng ăn thực tế.
- [x] Có lưu thời điểm bắt đầu ăn, món/gram và ghi chú thuốc/vận động.
- [x] Có liên kết glucose theo cửa sổ trước/sau ăn, hỗ trợ hai thứ tự tạo reading/nhật ký.
- [x] Có xem kết quả trước/sau ăn trong nhật ký.
- [x] Có tính/hiển thị mốc nhắc đo sau ăn.
- [ ] CHƯA LÀM: Nhắc đo thực sự qua thông báo nền hoặc lịch nhắc trên thiết bị.
- [ ] CẦN KIỂM CHỨNG: Nhiều bữa có cửa sổ chồng nhau, đo đúng thời điểm bắt đầu ăn và biên 30/60/120 phút.
- [ ] CHƯA LÀM: Tổng hợp nhiều bữa tương tự để điều chỉnh thứ tự ưu tiên khẩu phần.
- [ ] CHƯA LÀM — MỞ RỘNG: AI/XGBoost sau khi có đủ dữ liệu được kiểm định và baseline so sánh.

### 3.11. Web bác sĩ/bệnh nhân

- [x] Có đăng nhập và danh sách bệnh nhân theo quyền.
- [x] Có dashboard, biểu đồ, lịch sử đo, cảnh báo, hồ sơ, mục tiêu và nhật ký ăn.
- [x] Có phê duyệt phiên bản mục tiêu mới cho vai trò chuyên môn.
- [x] Có tạo 3 gợi ý, chỉnh gram và xác nhận đã ăn.
- [x] Đã thao tác trên trình duyệt: đăng nhập bác sĩ, xem dữ liệu, tạo gợi ý, đổi lượng cơm xuống 150g và lưu bữa.
- [x] Đã build Web bằng TypeScript/Vite thành công.
- [ ] CẦN KIỂM CHỨNG: Toàn bộ luồng PATIENT/DOCTOR/NUTRITIONIST/ADMIN trên giao diện.
- [x] Đã thêm guard phạm vi request, xử lý 401 và logout khi API lỗi; 3 test hàng đợi token kiểm tra phản hồi muộn không xóa phiên mới.
- [ ] CẦN KIỂM CHỨNG: Replay UI tự động đầy đủ cho chuyển bệnh nhân, hết hạn phiên và native khi mất mạng.
- [ ] CẦN KIỂM CHỨNG: Luồng xử lý cảnh báo/phê duyệt mục tiêu bằng trình duyệt, ngoài các kiểm thử API.

### 3.12. Mobile bệnh nhân

- [x] Có đăng nhập, nhập glucose, lịch sử, cảnh báo, khẩu phần, nhật ký và hồ sơ trong [ứng dụng Expo](../mobile-app/App.tsx).
- [x] Có mã tích hợp Expo SecureStore cho token native.
- [x] Có cấu hình API URL cho thiết bị và hướng dẫn LAN/Android Emulator.
- [x] Đã chạy TypeScript typecheck thành công.
- [x] Đã export bản Web từ Expo thành công.
- [ ] CẦN KIỂM CHỨNG: Chạy toàn bộ luồng trên Android thật/emulator và iOS nếu thuộc phạm vi.
- [ ] CẦN KIỂM CHỨNG: SecureStore, hết hạn phiên, khởi động lại app và đăng xuất trên native.
- [x] Đã có [biểu đồ Mobile](../mobile-app/GlucoseChart.tsx) theo thời gian, nguồn hợp lệ và vùng mục tiêu; typecheck/export Web đạt. Native vẫn cần thử thiết bị.
- [x] Có [bộ chọn ngày/giờ ăn](../mobile-app/MealTimeInput.tsx), dùng datetime-local trên Web và picker native; không yêu cầu bệnh nhân nhập ISO.
- [ ] CHƯA LÀM: Push/nhắc nền và kiểm thử app ở background.
- [ ] CHƯA LÀM: APK/AAB hoặc bản development build để bàn giao cài đặt.

### 3.13. Demo Mode

- [x] Có 2 bệnh nhân với mục tiêu carb khác nhau; B có dị ứng soy.
- [x] Có 1 bác sĩ được phân công cả hai bệnh nhân.
- [x] Có nhãn dữ liệu giả lập và API simulator bị giới hạn theo cấu hình demo.
- [x] Có mã Start/Pause/Reset và các kịch bản sau ăn, hạ mức 1, hạ mức 2.
- [x] Có kiểm thử reset không xóa dữ liệu nhập tay.
- [x] Có [kịch bản demo xuyên suốt](DEMO.md).
- [ ] CẦN KIỂM CHỨNG: Chạy lại Start/Pause/Reset trên Web sau các sửa đổi cuối về tiến độ và thời điểm phát.
- [x] DisabledDemoTest xác nhận người dùng có token nhận 404 khi phát/reset simulator với demo tắt; đạt trên H2/PostgreSQL.
- [ ] CHƯA LÀM: Bộ dữ liệu demo sạch, ổn định để khôi phục trước mỗi lần trình bày; smoke test hiện để lại bản ghi kiểm thử.
- [ ] CHƯA LÀM: Video demo và ảnh đầy đủ các màn hình phục vụ bảo vệ.

### 3.14. Kiểm thử và đánh giá

- [x] Có 6 ca kiểm thử bộ quy tắc cảnh báo trong [AlertRulesTest](../backend/src/test/java/vn/glucocare/AlertRulesTest.java).
- [x] Backend có 37 JUnit: 18 API, 6 alert, 3 hạ tầng, 7 quản trị/lịch sử, 1 mất kết nối dinh dưỡng, 1 tắt demo và 1 cấu hình local. Bộ mới đạt với cấu hình tích hợp PostgreSQL ngày 02/11.
- [x] Có 6 trường hợp pytest sau parametrization trong [test_engine.py](../nutrition-engine/test_engine.py).
- [x] Có [script HTTP smoke](../scripts/smoke.mjs), đã chạy đạt 11 nhóm với Spring Boot/FastAPI thật, cả trực tiếp lẫn qua Nginx Windows.
- [x] Có [Postman collection](../postman/GlucoCare.postman_collection.json).
- [x] Đã chạy lại 34 JUnit H2/PostgreSQL và đóng gói lại JAR.
- [x] Đã bổ sung workflow quản trị và replay Postman collection bằng Newman: 24 request và 25 assertion đạt.
- [ ] CHƯA LÀM: Kiểm thử tự động trình duyệt hoàn chỉnh và kiểm thử native.
- [x] Có 34 JUnit đạt trên PostgreSQL, gồm retry đồng thời, khóa/mở tài khoản, phân công và lịch sử. Có kiểm thử lỗi kết nối dinh dưỡng.
- [ ] CHƯA LÀM: Kiểm thử tải lớn, offline queue và phục hồi nhiều dịch vụ sau sự cố.
- [x] Có báo cáo kết quả kỹ thuật và giới hạn trong [TEST_REPORT.md](TEST_REPORT.md).
- [ ] CHƯA LÀM: Đánh giá định lượng trên tập dữ liệu có nhãn: sai số dinh dưỡng, tỷ lệ cảnh báo sai, độ trễ và hiệu quả lâm sàng.
- [x] Có [TEST_REPORT.md](TEST_REPORT.md), đã sửa liên kết tài liệu và ghi rõ các giới hạn chưa xác nhận.

### 3.15. Docker, Nginx, CI và triển khai

- [x] Đã viết Dockerfile cho Backend, Nutrition Engine và Web.
- [x] Đã viết [Compose](../compose.yml) gồm PostgreSQL, Nutrition Engine, Backend và Web.
- [x] Có PostgreSQL volume, healthcheck DB/engine và biến môi trường mẫu.
- [x] Đã viết [Nginx config](../doctor-web/nginx.conf): phục vụ Web, fallback SPA và proxy `/api/` tới `backend:8080`.
- [x] Cấu hình cổng host API mặc định 8088; cổng nội bộ Backend trong Compose vẫn 8080. Hai giá trị này phục vụ hai vị trí kết nối khác nhau.
- [x] Đã viết [GitHub Actions workflow](../.github/workflows/ci.yml) cho bốn thành phần.
- [x] Build và chạy toàn Compose đạt ngày 02/11 sau khi ổ C có đủ dung lượng; cả Backend/Web/Nutrition/PostgreSQL hoạt động. Sự cố hết ổ C ngày 31/10 giữ trong báo cáo như lịch sử.
- [x] Đã chạy Nginx Windows với server block của project (đổi root/listen/upstream cho local): nginx -t, 3 kiểm tra SPA/API/header và 11 nhóm smoke đều đạt.
- [x] Nginx container, DNS backend và network Compose đã được kiểm chứng bằng nginx -t, 3 kiểm tra proxy, 13 nhóm smoke và 6 nhóm quản trị qua proxy ngày 02/11.
- [ ] CẦN KIỂM CHỨNG: GitHub Actions thực sự chạy đạt trên repository remote.
- [ ] CHƯA LÀM: Triển khai môi trường demo được truy cập từ máy khác với hướng dẫn vận hành rõ ràng.
- [ ] CHƯA LÀM: HTTPS, quản lý secrets, giám sát, backup/restore và xử lý sự cố triển khai.

### 3.16. Báo cáo và bàn giao

- [x] Có [README](../README.md), [SRS](SRS.md), [kiến trúc/ERD](ARCHITECTURE.md) và [hướng dẫn demo](DEMO.md).
- [x] Có file tổng hợp công việc/checklist này để theo dõi phần đã làm và phần còn lại.
- [ ] CHƯA LÀM: Báo cáo đồ án 6 chương hoàn chỉnh theo yêu cầu trường/khoa.
- [ ] CHƯA LÀM: Danh mục tài liệu tham khảo, trích dẫn y khoa và nguồn thực phẩm đầy đủ.
- [ ] CHƯA LÀM: Slide bảo vệ, video demo và hướng dẫn cài đặt cho người nhận bàn giao.
- [ ] CẦN KIỂM CHỨNG: Checklist nghiệm thu có chữ ký/xác nhận và gói mã nguồn cuối cùng không chứa secrets/dữ liệu thật.
- [ ] CHƯA LÀM: Chốt commit/tag phiên bản bàn giao sau khi hoàn thành và kiểm thử; các thay đổi hiện chưa được commit trong phiên làm việc này.

## 4. Bằng chứng kiểm thử đã có

| Kiểm tra | Kết quả đã ghi nhận | Giới hạn |
|---|---|---|
| JUnit AlertRulesTest | 6 test, 0 failure, 0 error | Có báo cáo Surefire; không chứng minh hiệu quả lâm sàng |
| JUnit Backend | 34 test, 0 failure, 0 error mỗi DB | 6 lớp test; H2/PostgreSQL, outage dùng lỗi kết nối thật |
| pytest Nutrition Engine | 6 passed | Chạy engine/solver thực qua test; có cảnh báo deprecated từ thư viện |
| HTTP smoke | 11 nhóm đạt trực tiếp và qua Nginx Windows | Spring Boot → FastAPI thật; có tạo dữ liệu kiểm thử |
| Web build | `tsc --noEmit && vite build` thành công | Không thay thế kiểm thử mọi tương tác và mọi kích thước màn hình |
| Mobile typecheck | `tsc --noEmit` thành công | Không chứng minh hành vi trên Android/iOS |
| Expo export Web | Export thành công | Không phải APK/AAB hay kiểm thử thiết bị thật |
| Thao tác Web | Đăng nhập, xem dữ liệu, gợi ý/đổi gram/lưu bữa thành công | Chưa có bộ replay UI tự động đầy đủ |

Báo cáo JUnit hiện có nằm trong [thư mục Surefire](../backend/target/surefire-reports/); đây là đầu ra build, thường không được commit. JAR đã được đóng gói lại sau đợt sửa lỗi và kiểm thử. **Kết quả local/PostgreSQL/Nginx Windows không chứng nhận toàn Compose hoặc native Android/iOS**.

## 5. Thứ tự công việc nên làm tiếp

### P0 — Cập nhật sau đợt tiếp tục

1. Đã sửa và kiểm thử timestamp, quyền resolve và idempotency.
2. Đã đóng gói JAR; bộ mới 37 JUnit đạt trên H2 (31/10) và cấu hình PostgreSQL (02/11).
3. Đã chạy migration, bộ JUnit trên PostgreSQL riêng và HTTP toàn Compose.
4. Toàn Compose và Nginx container đã đạt ngày 02/11; có [script xác minh](../scripts/verify-validation.ps1) để chạy lại sau build.
5. Chạy lại demo từ đầu; xác minh simulator, mục tiêu phiên bản và liên kết sau ăn.

### P1 — Hoàn thiện luồng sử dụng bắt buộc

1. Bổ sung tạo/cập nhật hồ sơ, quản lý tài khoản và phân công bệnh nhân theo phạm vi nghiệm thu.
2. Kiểm thử Mobile trên Android; hoàn thiện nhập thời gian và biểu đồ Mobile.
3. Tích hợp FCM/nhắc nền và cơ chế gửi/xác nhận/chuyển tiếp nếu yêu cầu bắt buộc.
4. Hoàn thiện xử lý mất mạng, retry, chống trùng và phản hồi lỗi.
5. Kiểm duyệt thực phẩm và bổ sung ràng buộc dinh dưỡng phù hợp phạm vi được duyệt.

### P2 — Hoàn tất hồ sơ bảo vệ và bàn giao

1. Hoàn thiện Use Case/Activity Diagram, Figma và tài liệu thiết kế.
2. Viết báo cáo kiểm thử và báo cáo đồ án đầy đủ, bổ sung số liệu có thể kiểm chứng.
3. Chuẩn bị dữ liệu demo sạch, ảnh/video, slide và gói cài đặt Mobile.
4. Kiểm tra trên máy khác, chốt phiên bản và bàn giao hướng dẫn vận hành.

**Điều kiện đánh dấu hoàn tất toàn project:** các mục bắt buộc theo phạm vi đã chốt đều có sản phẩm và bằng chứng kiểm thử; những phần hoãn hoặc mở rộng phải được ghi rõ, không trình bày như đã tích hợp.
