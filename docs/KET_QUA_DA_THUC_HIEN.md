# TỔNG HỢP KẾT QUẢ ĐÃ THỰC HIỆN — GLUCOCARE

**Dự án:** Hệ thống giám sát đường huyết, cảnh báo bất thường và gợi ý khẩu phần cá nhân hóa.  
**Ngày tổng hợp:** 04/11/2026.  
**Căn cứ:** mã nguồn hiện tại, [kịch bản demo](DEMO.md), [báo cáo kiểm thử](TEST_REPORT.md) và [checklist công việc](TONG_HOP_CONG_VIEC_CHECKLIST.md).

Tài liệu này tổng hợp sản phẩm và chức năng đã xây dựng để phục vụ báo cáo tiến độ, trình diễn và bàn giao. Kết quả kiểm thử được dẫn lại từ các đợt đã ghi nhận; việc tổng hợp tài liệu ngày 04/11 không phải một lần chạy lại toàn bộ hệ thống.

## 1. Sản phẩm đã xây dựng

Project đã có luồng sử dụng xuyên suốt: bệnh nhân ghi glucose → hệ thống kiểm tra và tạo cảnh báo → chuyên viên theo dõi → gợi ý khẩu phần theo mục tiêu cá nhân → ghi nhận lượng ăn thực tế → liên kết glucose trước/sau ăn.

| Sản phẩm | Công nghệ | Kết quả đã thực hiện |
|---|---|---|
| Backend/API | Java 17, Spring Boot 3.5.9, Spring Security, JDBC | Xác thực, phân quyền, hồ sơ, mục tiêu, glucose, cảnh báo, bữa ăn, quản trị và audit |
| Web | React 19, TypeScript, Vite | Giao diện bệnh nhân, bác sĩ/chuyên viên và quản trị; dashboard, biểu đồ, lịch sử, dinh dưỡng, hồ sơ và simulator |
| Mobile | React Native, Expo SDK 54, TypeScript | Giao diện bệnh nhân: nhập glucose, xem lịch sử/cảnh báo, khẩu phần, nhật ký, hồ sơ và đổi mật khẩu |
| Nutrition Engine | Python, FastAPI, OR-Tools CP-SAT | Tính khẩu phần theo gram, ràng buộc dinh dưỡng và dị ứng; cung cấp tối đa ba phương án |
| Cơ sở dữ liệu | PostgreSQL, H2, Flyway | Schema, migration V1/V2, lưu bền dữ liệu; H2 cho local và PostgreSQL cho stack Compose |
| Thư viện client dùng chung | TypeScript | Kiểu dữ liệu, gọi API, tính tổng dinh dưỡng và quản lý lưu token |
| Môi trường triển khai thử | Docker Compose, Nginx | Đã build/chạy Backend, Web, Nutrition Engine và PostgreSQL cùng kiểm thử API qua proxy |

Mã nguồn tương ứng: [Backend](../backend/), [Web](../doctor-web/), [Mobile](../mobile-app/), [Nutrition Engine](../nutrition-engine/) và [thành phần dùng chung](../shared/).

## 2. Chức năng đã thực hiện

### 2.1. Tài khoản, đăng nhập và phân quyền

- Đăng nhập, đăng xuất và lấy thông tin người dùng hiện tại.
- Phân vai PATIENT, DOCTOR, NUTRITIONIST và ADMIN.
- Bệnh nhân truy cập hồ sơ của mình; chuyên viên truy cập bệnh nhân được phân công.
- Kiểm tra quyền ở API, bao gồm từ chối bệnh nhân A truy cập dữ liệu bệnh nhân B.
- Mật khẩu dùng BCrypt; token phiên ngẫu nhiên được lưu dưới dạng hash trong database.
- Đổi mật khẩu trên Web/Mobile và thu hồi các phiên cũ.
- Kiểm tra tài khoản đang hoạt động khi đăng nhập và xác thực bearer token.
- Xử lý phiên hết hạn/401; có cơ chế bảo vệ để phản hồi muộn của phiên cũ không xóa token phiên mới.
- Có giới hạn thử sai đăng nhập theo cửa sổ thời gian trong tiến trình.

### 2.2. Quản trị tài khoản và phân công

- Khởi tạo ADMIN cho demo hoặc bootstrap bằng biến môi trường khi chưa có quản trị viên.
- Tìm tài khoản theo tên/email, lọc vai trò và phân trang.
- Tạo tài khoản bác sĩ hoặc chuyên gia dinh dưỡng với mật khẩu ban đầu.
- Khóa/mở tài khoản với lý do bắt buộc; khóa thu hồi phiên, mở lại yêu cầu đăng nhập mới.
- Chặn thao tác tự khóa tài khoản quản trị đang sử dụng.
- Thêm/gỡ phân công chuyên viên–bệnh nhân; không tạo trùng khi thêm lại cùng phân công.
- Xem audit có phân trang, ghi đối tượng thao tác và lý do thay đổi trạng thái.
- ADMIN không được tự thực hiện quyền chuyên môn như phê duyệt mục tiêu hoặc kết thúc cảnh báo.

Chi tiết: [hướng dẫn quản trị và lịch sử](ADMIN_AND_HISTORY.md).

### 2.3. Hồ sơ bệnh nhân và mục tiêu cá nhân

- Bác sĩ tạo tài khoản bệnh nhân, hồ sơ và mục tiêu phiên bản đầu trong một thao tác.
- Bác sĩ tạo được tự phân công cho bệnh nhân mới.
- Xem/cập nhật thông tin hồ sơ theo quyền: chiều cao, cân nặng, thuốc, bệnh nền và dị ứng.
- Quản lý mục tiêu glucose và khoảng carbohydrate/năng lượng cho bữa ăn.
- Phê duyệt mục tiêu mới theo phiên bản, giữ lịch sử và người phê duyệt.
- Bệnh nhân không tự sửa dữ liệu chuyên môn hoặc phê duyệt mục tiêu.

### 2.4. Ghi nhận, lịch sử và thống kê glucose

- Nhập giá trị glucose, thời điểm, bối cảnh, nguồn, chất lượng, triệu chứng và nhu cầu hỗ trợ.
- Hỗ trợ mg/dL và mmol/L; chuẩn hóa về mg/dL, đồng thời giữ giá trị và đơn vị gốc.
- Phân biệt nguồn MANUAL, SMBG, CGM và SIMULATOR trong dữ liệu. Việc có trường nguồn chưa phải kết nối thiết bị thật.
- Kiểm tra dữ liệu đầu vào và dùng khóa chống trùng cho thao tác gửi lại.
- Kiểm tra xung đột khi dùng lại khóa nhưng thay đổi nội dung; có xử lý ghi đồng thời theo bệnh nhân.
- Hiển thị biểu đồ, lịch sử phân trang và lọc theo thời gian/bối cảnh/nguồn trên Web.
- Tính thống kê toàn bộ dữ liệu phù hợp bộ lọc: số bản ghi, số hợp lệ, trung bình, min/max, số thấp và tỷ lệ trong mục tiêu.
- Xuất CSV của trang lịch sử đang xem.
- Mobile có lịch sử và biểu đồ glucose với vùng mục tiêu.

Thống kê dùng mục tiêu hiện tại và tỷ lệ số bản ghi; không phải CGM time-in-range hoặc tái dựng mục tiêu tại từng lần đo lịch sử.

**Cập nhật 04/11:** đã hoàn thiện nút xuất toàn bộ theo bộ lọc, giới hạn 10.000 reading và kiểm thử tải CSV trên trình duyệt. Backend từ chối 10.001 bản ghi thay vì cắt ngầm.

### 2.5. Cảnh báo bất thường

- Có bộ quy tắc cảnh báo độc lập với engine dinh dưỡng.
- Phân biệt các kịch bản demo hạ glucose mức 1, mức 2 và tăng sau ăn.
- Xử lý bối cảnh đo, dữ liệu nghi vấn, bản ghi quá khứ và nhu cầu hỗ trợ.
- Lưu sự kiện cảnh báo, mục tiêu áp dụng và trạng thái PENDING/DELIVERED/ACKNOWLEDGED/RESOLVED.
- Bệnh nhân xác nhận đã xem; thao tác này không tự kết thúc theo dõi.
- Chuyên viên được phân quyền có thể kết thúc cảnh báo đã xác nhận.
- Ghi nhận yêu cầu chuyển tiếp và thời điểm yêu cầu.
- Web/Mobile cập nhật cảnh báo trong ứng dụng bằng polling khoảng 15 giây.
- Đã có kiểm thử xác nhận lỗi kết nối Nutrition Engine không ngăn lưu glucose và tạo cảnh báo.

Yêu cầu chuyển tiếp hiện chỉ được lưu; chưa gửi SMS, cuộc gọi hoặc push thật. Trạng thái trong database chưa phải bằng chứng vận chuyển thông báo qua kênh bên ngoài.

### 2.6. Gợi ý dinh dưỡng cá nhân hóa

- Engine FastAPI dùng OR-Tools CP-SAT để tối ưu định lượng thực phẩm.
- Lấy khoảng carbohydrate/năng lượng từ mục tiêu đã duyệt của bệnh nhân.
- Lọc thực phẩm theo dị ứng được hỗ trợ; có kịch bản bệnh nhân B dị ứng soy.
- Từ chối gợi ý khi bệnh nền/dị ứng chưa được hỗ trợ, thay vì tự suy đoán quy tắc.
- Trả tối đa ba phương án, gồm món ăn, số gram, dinh dưỡng và lý do.
- Báo rõ khi không có phương án thỏa ràng buộc.
- Cho phép thay đổi số gram và cập nhật tổng carb/kcal/protein/chất béo/chất xơ.
- Backend tính lại dinh dưỡng từ food ID và gram khi lưu bữa ăn.
- Hiển thị mô tả nguồn và cách chế biến thực phẩm.

Dataset hiện có bảy thực phẩm tham khảo trong [foods.json](../nutrition-engine/foods.json). Nguồn và quy tắc chuyên môn chưa được chuyên gia kiểm duyệt; đây chưa phải catalog thực phẩm đầy đủ hoặc thực đơn điều trị đã được xác nhận.

### 2.7. Nhật ký ăn và phản hồi sau ăn

- Lưu thời điểm bắt đầu ăn, món, gram thực tế và ghi chú thuốc/vận động.
- Lưu đúng lượng thực tế ngay cả khi nằm ngoài mục tiêu và hiển thị thông báo tương ứng.
- Liên kết glucose trong cửa sổ trước ăn 30 phút và sau ăn 60–120 phút.
- Hỗ trợ hai thứ tự: có reading trước rồi tạo nhật ký, hoặc tạo nhật ký trước rồi ghi reading.
- Hiển thị reading trước/sau ăn trong nhật ký.
- Tính mốc nhắc đo sau ăn để hiển thị.
- Web có nút đặt giờ bữa ăn demo lùi 150 phút và chọn bữa để liên kết simulator.
- Mobile có bộ chọn ngày/giờ bữa ăn.

Mốc nhắc hiện được hiển thị trong nhật ký; chưa phải thông báo nền trên điện thoại.

### 2.8. Chế độ demo

- Có hai bệnh nhân A/B với mục tiêu carb khác nhau; B có dị ứng soy.
- Có bác sĩ được giao A/B và tài khoản quản trị demo.
- Gắn nhãn dữ liệu giả lập, giới hạn API simulator bằng cấu hình demo.
- Có kịch bản sau bữa ăn sáu điểm, hạ mức 1 ở 65 mg/dL và hạ mức 2 ở 48 mg/dL.
- Có Start, Pause, Tiếp tục và Reset; retry giữ khóa chống trùng của điểm chưa xác nhận.
- Chọn bữa ăn để timeline giả lập khớp cửa sổ liên kết trước/sau ăn.
- Reset chỉ xóa dữ liệu simulator liên quan, giữ lần đo nhập tay, nhật ký và dữ liệu bệnh nhân khác.
- Khi tắt demo, API simulator trả 404 kể cả với token hợp lệ.
- Có kịch bản demo 15 bước, hướng dẫn chuẩn bị và khắc phục lỗi.

Hướng dẫn trình diễn: [DEMO.md](DEMO.md).

## 3. Cơ sở dữ liệu, vận hành và công cụ

- Có schema cho users, sessions, hồ sơ, phân công, mục tiêu phiên bản, readings, alerts, kế hoạch ăn, nhật ký, liên kết và audit.
- Có khóa ngoại, ràng buộc dữ liệu và chống trùng theo patient/idempotency key.
- Có Flyway V1 khởi tạo schema và V2 bổ sung trạng thái tài khoản cùng chi tiết audit.
- Đã xử lý chuẩn hóa timestamp UTC giữa H2/PostgreSQL và so sánh thời điểm theo instant.
- Có cấu hình môi trường mẫu, Dockerfile, Compose, Nginx và task VS Code.
- Có môi trường Compose kiểm thử riêng, tách cổng, project và database kiểm thử.
- Có script build/xác minh stack, smoke HTTP, kiểm tra proxy và OpenAPI.
- Có Swagger/OpenAPI và Postman collection.
- Có workflow GitHub Actions cho Backend, Web, Mobile và Nutrition Engine; chưa ghi nhận CI remote chạy đạt.

## 4. Kết quả kiểm thử đã ghi nhận

Các số liệu dưới đây lấy từ [TEST_REPORT.md](TEST_REPORT.md), ưu tiên kết quả mới nhất tại mục 8–9. Không cộng các lượt chạy lại trên nhiều database/proxy thành số tình huống nghiệp vụ khác nhau.

| Nhóm kiểm tra | Kết quả đã ghi nhận | Phạm vi / thời điểm |
|---|---|---|
| Backend trên H2 | 37 test đạt | Đợt hoàn thiện demo ngày 31/10 |
| Backend với cấu hình PostgreSQL | 37 test; 0 failure, 0 error, 0 skip | Ngày 02/11; tích hợp dùng database test riêng, unit/cấu hình không truy cập DB |
| Nutrition Engine | 6 pytest đạt | Bằng chứng đợt trước; ngày 02/11 chưa chạy lại pytest độc lập |
| Simulator client | 7/7 test đạt | Chạy lại ngày 02/11 |
| Session store | 3/3 test đạt | Chạy lại ngày 02/11; dùng storage adapter kiểm thử |
| Docker Compose | Build/chạy toàn stack đạt | Ngày 02/11: PostgreSQL, Backend, Nutrition Engine, Web |
| Nginx container | Kiểm tra cấu hình và 3 kiểm tra proxy đạt | Ngày 02/11: SPA fallback, API 401 JSON và header |
| HTTP nghiệp vụ | 13/13 nhóm smoke đạt trực tiếp và qua proxy | Ngày 02/11; Backend gọi Nutrition Engine thật |
| HTTP quản trị/lịch sử | 6/6 nhóm đạt trực tiếp và qua proxy | Ngày 02/11 |
| Postman qua Newman | 24 request, 25 assertion; 0 lỗi | Ngày 02/11, qua Nginx |
| OpenAPI | Endpoint quản trị/lịch sử và bearer scheme đạt | Ngày 02/11 |
| Web | Production build đạt | Có build trong Docker và bằng chứng build local |
| Mobile | Typecheck đạt; có bằng chứng Expo export Web | Typecheck chạy lại ngày 02/11; export Web từ đợt trước |

Các thao tác Web đã được ghi nhận gồm: đăng nhập, tạo/cập nhật bệnh nhân, quản trị/phân công, lọc lịch sử, tạo gợi ý, đổi gram, lưu bữa, Start → Pause → Tiếp tục và đối chiếu liên kết trước/sau ăn. Chưa có bộ kiểm thử UI tự động bao phủ mọi màn hình.

Việc kiểm thử Compose thành công ngày 02/11 đã giải quyết tình trạng bị chặn do dung lượng ổ C ở lần thử trước. Đây là kết quả vận hành thử đã ghi nhận, không khẳng định các dịch vụ vẫn đang chạy tại thời điểm đọc tài liệu.

## 5. Tài liệu và sản phẩm hỗ trợ đã có

| Tài liệu / sản phẩm | Nội dung |
|---|---|
| [README](../README.md) | Thành phần, cài đặt, chạy local/Docker, Mobile và kiểm thử |
| [SRS](SRS.md) | Yêu cầu, quy tắc nghiệp vụ, giới hạn và tiêu chí nghiệm thu |
| [Kiến trúc](ARCHITECTURE.md) | Kiến trúc, ERD, data dictionary và sequence diagram |
| [Use Case](USE_CASES.md) | Actor, luồng chính/ngoại lệ và Activity Diagram |
| [Quản trị và lịch sử](ADMIN_AND_HISTORY.md) | Bootstrap ADMIN, phân công, khóa/mở, audit và API lịch sử |
| [Demo](DEMO.md) | Chuẩn bị, 15 bước trình diễn, kiểm thử và khắc phục lỗi |
| [Báo cáo kiểm thử](TEST_REPORT.md) | Kết quả, bằng chứng, lỗi đã sửa và giới hạn kiểm chứng |
| [Checklist](TONG_HOP_CONG_VIEC_CHECKLIST.md) | Theo dõi phần đã làm, chưa làm và cần kiểm chứng |
| [Ảnh giao diện](images/) | Ảnh minh họa các màn hình đã lưu |
| [Postman](../postman/) | Collection kiểm tra API |

## 6. Phần còn lại cần hoàn thiện hoặc kiểm chứng

| Hạng mục | Tình trạng |
|---|---|
| Android/iOS thực tế | Chưa xác nhận đầy đủ trên thiết bị/emulator; cần kiểm tra SecureStore, hết hạn phiên và khởi động lại |
| Push/nhắc nền, SMS/cuộc gọi | Có mã push/receipt/retry và nhắc native; chưa nghiệm thu provider/thiết bị thật, chưa có SMS/cuộc gọi |
| Thiết bị SMBG/CGM | Chưa kết nối thiết bị thật |
| Mất mạng/offline | Có queue tối đa 20 reading, SecureStore native, backoff và 6 test; còn kiểm nghiệm thiết bị/mất mạng thực |
| Quên mật khẩu/thư mời | Chưa có luồng qua email hoặc kênh liên lạc thật |
| Dữ liệu dinh dưỡng | Cần đối chiếu nguồn cụ thể, kiểm duyệt chuyên môn và mở rộng thực phẩm/ràng buộc |
| Quản trị thực phẩm | Có V4, API/Web phiên bản DRAFT/SOURCE_REVIEWED, audit và snapshot; dữ liệu/chuyên môn còn cần người duyệt |
| CSV toàn bộ | Đã có UI/API, giới hạn và kiểm thử JUnit/E2E |
| UI toàn bộ/responsive | Cần kiểm tra đủ vai trò, màn nhỏ, tình huống lỗi và accessibility |
| Triển khai ngoài môi trường thử | Chưa xác nhận HTTPS, backup/restore tự động, giám sát và kiểm thử tải lớn |
| CI remote | Có cấu hình; chưa có bằng chứng workflow remote chạy đạt |
| Hồ sơ bảo vệ | Còn Figma, báo cáo đồ án đầy đủ, slide, video demo và gói Mobile cài đặt |

## 7. Đoạn mô tả có thể dùng trong báo cáo tiến độ

Đề tài đã xây dựng hệ thống GlucoCare gồm Backend Spring Boot, Web React, Mobile Expo và engine dinh dưỡng FastAPI kết hợp OR-Tools CP-SAT. Hệ thống hỗ trợ quản lý tài khoản và phân quyền theo bệnh nhân, quản lý hồ sơ và mục tiêu cá nhân có phiên bản, ghi nhận và thống kê glucose, cảnh báo bất thường, gợi ý khẩu phần theo gram, nhật ký ăn và liên kết glucose trước/sau ăn. Chế độ demo có dữ liệu giả lập, simulator và kịch bản trình diễn xuyên suốt. Đã ghi nhận kiểm thử Backend trên H2 và PostgreSQL, API xuyên stack, Postman, build Web, typecheck Mobile và vận hành toàn stack bằng Docker Compose. Phạm vi hiện tại phục vụ đồ án/demo; kiểm thử native, thông báo nền, kết nối thiết bị thật, kiểm duyệt chuyên môn và các yêu cầu triển khai thực tế còn cần tiếp tục hoàn thiện.

## 8. Đợt hoàn thiện theo checklist PDF ngày 04/11

- 52 JUnit đạt trên H2 và PostgreSQL test riêng; 15 pytest đạt.
- Đã chạy 7 Playwright case gồm bốn vai trò, CSV, luồng bệnh nhân/chuyên viên và ba viewport.
- Bổ sung BEDTIME, xử lý mili giây, liên kết bữa chồng nhau nhất quán và audit chuyển tiếp không ghi đè thời điểm.
- Có hàng đợi Mobile tách bệnh nhân; có mã thông báo, ticket/receipt và lập lịch nhắc native. Chưa đồng nghĩa đã gửi push thật.
- Có quản trị catalog phiên bản, hồ sơ nguồn và rubric Food Confidence không phải xác suất y khoa.
- Backup/restore PostgreSQL đã diễn tập thành công; có metrics/health, script tải và cấu hình HTTPS chờ DNS/server.
- Đã build APK arm64-v8a/x86_64, có checksum và cài được emulator; kiểm tra luồng native tiếp tục được ghi trong nghiệm thu.
- Có báo cáo kỹ thuật sáu chương, slide PDF và video Web MP4; báo cáo tốt nghiệp theo mẫu trường còn cần thông tin người thực hiện.

Trạng thái từng tiêu chí và phần còn lại được theo dõi tại [bảng 92 mục](CHECKLIST_NGHIEM_THU_92_MUC.md). Đây là nguồn theo dõi mới cho đợt này, không tự chuyển các phụ thuộc chuyên gia/thiết bị/dịch vụ thành hoàn thành.
