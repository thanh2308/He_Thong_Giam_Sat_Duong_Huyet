# GLUCOCARE

Báo cáo kỹ thuật và kết quả kiểm thử hệ thống

Ngày biên soạn: 04/11/2026. Bản phục vụ báo cáo đồ án; cần bổ sung thông tin sinh viên, giảng viên, biểu mẫu và quy định trích dẫn của trường trước khi nộp.

## Chương 1. Bài toán và phạm vi

### 1.1. Mục tiêu

GlucoCare tổ chức dữ liệu đường huyết, cảnh báo và nhật ký ăn của bệnh nhân giả lập trong cùng một hệ thống. Bệnh nhân nhập lần đo, xem thông báo và ghi lượng ăn thực tế. Chuyên viên được phân công theo dõi hồ sơ và phê duyệt mục tiêu cá nhân. Quản trị viên quản lý tài khoản, phân công và hồ sơ nguồn thực phẩm.

Luồng nghiệm thu chính gồm: ghi glucose → tạo cảnh báo theo quy tắc → xác nhận đã xem → tạo khẩu phần theo mục tiêu → lưu bữa ăn → liên kết glucose trước/sau ăn → chuyên viên xem kết quả.

### 1.2. Phạm vi triển khai

Sản phẩm gồm Web React, Mobile Expo, API Spring Boot, Nutrition Engine FastAPI/OR-Tools và PostgreSQL. H2 phục vụ local/test. Docker Compose tạo môi trường kiểm thử tách khỏi dữ liệu trình diễn khác.

Chế độ demo sử dụng hai bệnh nhân A/B với mục tiêu carbohydrate khác nhau, bác sĩ được phân công và quản trị viên. Mọi bản ghi giả lập được gắn nguồn SIMULATOR; nguồn MANUAL, SMBG và CGM trong schema không chứng minh đã kết nối thiết bị thật.

### 1.3. Điều kiện sử dụng

Đây là bản nghiên cứu/đồ án. Hệ thống chưa được đánh giá hiệu quả lâm sàng. Không dùng kết quả của đồ án để tự kê thuốc hoặc điều chỉnh insulin. Kiểm duyệt chuyên môn, dữ liệu hợp pháp và thủ tục nghiên cứu là điều kiện độc lập trước khi sử dụng trên bệnh nhân thật.

## Chương 2. Mô hình dữ liệu và phương pháp

### 2.1. Dữ liệu glucose

Một lần đo gồm giá trị và đơn vị gốc, giá trị chuẩn hóa mg/dL, thời điểm, bối cảnh, nguồn, chất lượng, triệu chứng, nhu cầu hỗ trợ và khóa chống trùng. Bối cảnh gồm lúc đói, trước ăn, sau ăn, trước ngủ và bất kỳ.

Thời điểm được xử lý theo instant UTC, chuẩn hóa tới mili giây. Hai chuỗi thời gian khác múi giờ nhưng cùng instant được xem là cùng thời điểm khi đối chiếu retry. API chặn khoảng nhập ngoài giới hạn kỹ thuật, thời điểm không hợp lệ và nguồn giả lập đi sai endpoint.

### 2.2. Thống kê và cảnh báo

Thống kê được tính trên toàn bộ kết quả phù hợp bộ lọc. Trung bình/min/max dùng bản ghi VALID. Tỷ lệ trong mục tiêu là tỷ lệ số lần đo theo mục tiêu hiện tại; không phải CGM time-in-range.

Bộ quy tắc cảnh báo độc lập với bộ tối ưu dinh dưỡng. Quy tắc phân biệt dữ liệu cần xác minh, nhu cầu hỗ trợ, glucose dưới/ngang/trên các mốc kiểm thử và bối cảnh đo. Nội dung thông báo y tế cần chuyên gia duyệt riêng; kiểm thử phần mềm chỉ xác nhận mã làm đúng đặc tả hiện tại.

### 2.3. Phương pháp tối ưu khẩu phần

Engine dùng OR-Tools CP-SAT để chọn định lượng thực phẩm trong khoảng carbohydrate/năng lượng đã được phê duyệt và kiểm tra ràng buộc protein của bản đồ án. Dị ứng được lọc trước tối ưu. Hồ sơ có bệnh nền chưa được hỗ trợ bị từ chối thay vì tự suy diễn hướng dẫn.

Carbohydrate trong dataset hiện tại được khai báo là carbohydrate khả dụng, theo quy ước carbohydrate tổng trừ chất xơ của nguồn tham khảo. Dữ liệu tính theo 100g phần ăn được và có trạng thái chế biến. Giá trị thiếu hoặc không hữu hạn bị từ chối; không tự điền GI, giống gạo hoặc độ chín chưa biết.

### 2.4. Hồ sơ nguồn thực phẩm

Bảy thực phẩm tham khảo được giữ nguyên số liệu hiện hữu và bổ sung metadata về đơn vị, định nghĩa carb, biến thể UNKNOWN và trạng thái chưa kiểm duyệt. Chỉ số Food Confidence chấm mức độ đầy đủ của hồ sơ: nguồn/URL 25 điểm, đơn vị/định nghĩa carb 25, chế biến/dị nguyên 20, mã nguồn cụ thể 20 và ghi nhận người/ngày duyệt 10. Tổng điểm không phải xác suất đúng y khoa hoặc sai số đo.

Các phiên bản quản trị bắt đầu ở DRAFT. Phiên bản SOURCE_REVIEWED mới được dùng để tạo gợi ý mới. Thao tác này thể hiện quản trị hồ sơ nguồn, không thay thế phê duyệt lâm sàng. Nhật ký sử dụng snapshot thực phẩm của kế hoạch đã chọn để tránh sửa nguồn làm thay đổi tính lại bữa cũ.

## Chương 3. Phân tích và thiết kế

### 3.1. Vai trò

| Vai trò | Trách nhiệm | Giới hạn |
|---|---|---|
| PATIENT | Nhập glucose, xác nhận đã xem, ghi bữa ăn và xem hồ sơ của mình | Không duyệt mục tiêu hoặc kết thúc cảnh báo |
| DOCTOR | Tạo/cập nhật bệnh nhân, xem dữ liệu được giao, duyệt mục tiêu và xử lý cảnh báo | Không xem bệnh nhân chưa được phân quyền |
| NUTRITIONIST | Theo dõi và thực hiện nghiệp vụ chuyên môn được phân quyền | Phụ thuộc phân công bệnh nhân |
| ADMIN | Tài khoản, khóa/mở, phân công, audit và hồ sơ nguồn thực phẩm | Không mặc nhiên có quyền chuyên môn |

### 3.2. Kiến trúc

Web/Mobile gọi API Spring Boot qua HTTPS/proxy theo môi trường. Backend thực thi phân quyền và nghiệp vụ, lưu PostgreSQL và gọi Nutrition Engine nội bộ. Nginx phục vụ Web và chuyển tiếp API. Cấu hình staging bổ sung Caddy cho chứng chỉ TLS khi có tên miền thực.

Thông báo được tách thành sự kiện cảnh báo và bản ghi phân phối. Worker gửi qua Expo Push Service chỉ khi cấu hình bật. Ticket được chấp nhận, biên nhận được nhà cung cấp chấp nhận, lỗi và kết quả chưa xác nhận là các trạng thái riêng; chúng không tự thay đổi trạng thái xử lý lâm sàng của cảnh báo.

### 3.3. Database

Flyway V1 tạo users, sessions, patient_profiles, care_assignments, glucose_targets, glucose_readings, alerts, meal_plans, meal_logs, meal_glucose_links và audit_logs. V2 bổ sung trạng thái tài khoản và chi tiết audit. V3 thêm thiết bị và bản ghi phân phối thông báo. V4 thêm catalog thực phẩm và các phiên bản dữ liệu.

Khóa ngoại bảo vệ liên kết thực thể. Unique key theo bệnh nhân/khóa gửi lại ngăn tạo trùng lần đo. Ghi glucose và nhật ký ăn khóa cùng hồ sơ bệnh nhân để tuần tự hóa thao tác liên quan. Phiên bản mục tiêu và snapshot kế hoạch giữ lịch sử nghiệp vụ.

### 3.4. Liên kết bữa ăn

Cửa sổ BEFORE từ -30 phút tới đúng thời điểm bắt đầu ăn; AFTER từ +60 tới +120 phút, bao gồm biên. Khi nhiều bữa phù hợp, chọn bữa có thời điểm bắt đầu gần nhất theo thứ tự thời gian giảm dần, sau đó theo ID để phá hòa. Tạo bữa sau khi đã có reading cũng áp dụng cùng quy tắc và tính lại liên kết liên quan.

## Chương 4. Hiện thực

### 4.1. API và bảo vệ dữ liệu

Token phiên ngẫu nhiên được lưu dạng hash. Mật khẩu dùng BCrypt. API kiểm tra tài khoản enabled và quyền theo bệnh nhân ở từng nghiệp vụ. Khóa tài khoản và đổi mật khẩu thu hồi phiên cũ. Quản trị không tự khóa chính mình. Audit ghi đối tượng, actor, lý do và thời điểm thao tác; API danh sách tài khoản không trả password hash/token.

### 4.2. Lịch sử và CSV

Web có bộ lọc thời gian/bối cảnh/nguồn, phân trang và thống kê phía server. Người dùng có thể xuất trang hiện tại hoặc toàn bộ kết quả lọc. Xuất toàn bộ tối đa 10.000 reading; vượt giới hạn trả lỗi yêu cầu thu hẹp bộ lọc, không cắt dữ liệu âm thầm. CSV có tiêu đề tiếng Việt, dấu nháy theo ô và BOM UTF-8 cho công cụ bảng tính.

### 4.3. Ngoại tuyến

Mobile lưu tối đa 20 lần đo chưa xác nhận, mỗi bản có thời điểm và idempotency key cố định. Native dùng SecureStore theo bệnh nhân và giới hạn kích thước mỗi bản. Web preview chỉ giữ hàng đợi trong bộ nhớ. Đồng bộ chỉ xóa sau phản hồi thành công; timeout giữ nguyên khóa để retry an toàn. Lỗi xác thực/xung đột được giữ lại để kiểm tra. Retry tự động dùng backoff và có giới hạn; có nút thử lại và xem xét xóa bản trên thiết bị.

Hàng đợi chưa phải cơ chế phát cảnh báo khi hoàn toàn ngoại tuyến. Cảnh báo mới chỉ được máy chủ tạo sau khi nhận dữ liệu. Màn hình nêu lần cập nhật thành công gần nhất và nhắc không chờ đồng bộ khi cần hỗ trợ khẩn cấp.

### 4.4. Thông báo thiết bị

Ứng dụng có thao tác xin quyền, đăng ký Expo push token và lập lịch nhắc sau ăn trên native. Payload push dùng nội dung chung, tránh đưa giá trị glucose/tên bệnh nhân lên màn hình khóa. Thiết bị gắn với phiên; logout, hết hạn phiên hoặc khóa tài khoản ngăn gửi tiếp.

Worker có giới hạn lần thử, backoff, khóa chống xử lý đồng thời và xử lý DeviceNotRegistered. Timeout khi gửi được đánh dấu UNKNOWN để không tự gửi lặp khi chưa biết nhà cung cấp đã nhận hay chưa. Receipt chỉ phản ánh nhà cung cấp, chưa chứng minh người dùng đã xem. PUSH_ENABLED mặc định false. Gửi thật còn cần tài khoản Expo/FCM/APNs, cấu hình và nghiệm thu trên thiết bị.

### 4.5. Vận hành

Có health liveness/readiness, metrics giới hạn quyền quản trị, script giám sát và kiểm thử tải đọc cục bộ. Backup dùng định dạng pg_dump custom, sao chép file nhị phân không qua pipeline văn bản PowerShell. Diễn tập restore tạo database tên ngẫu nhiên, đối chiếu số bản ghi và không ghi đè database demo. Bản backup chứa dữ liệu và cần được lưu riêng tư.

## Chương 5. Kiểm thử và kết quả

### 5.1. Phương pháp

Kết hợp unit test, kiểm thử API có database, fault injection khi Nutrition Engine không kết nối được, HTTP xuyên stack, trình duyệt tự động và kiểm tra native. Các ca dùng dữ liệu giả lập. Mỗi lần chạy cần đối chiếu source manifest/commit; không dùng kết quả cũ để xác nhận thay đổi mới.

### 5.2. Bằng chứng đã thu được trong đợt hoàn thiện

| Kiểm tra | Bằng chứng đã ghi nhận trong phiên |
|---|---|
| Baseline trước đợt sửa | 37 JUnit H2, 6 pytest và typecheck Mobile đạt |
| Backend sau mở rộng catalog | 49 JUnit H2 đạt ở lượt chạy đã ghi nhận; có bổ sung ca tiếp theo cần đối chiếu bảng nghiệm thu mới nhất |
| Nutrition Engine | 15 pytest đạt, gồm quy tắc đơn vị, dữ liệu không hữu hạn, rubric và snapshot |
| Ngoại tuyến | 6 test giao thức hàng đợi đạt; cần nghiệm thu SecureStore trên native |
| Trình duyệt | 7 ca đạt: bốn vai trò, CSV, cảnh báo/bữa ăn và ba viewport |
| Compose | Đã chạy lại smoke 13 nhóm và quản trị/lịch sử 6 nhóm, trực tiếp và qua proxy |
| Backup/restore | Đã tạo backup và restore sang database riêng, đối chiếu số lượng thành công |
| Tải đọc cục bộ | 100 request, 5 worker, 0 lỗi; P95 khoảng 81,7 ms ở lần đo đã lưu |

Đây là bằng chứng của các lượt kiểm tra trong quá trình làm việc. Trạng thái release cuối, PostgreSQL mới nhất, native, Postman và source hash được ghi riêng trong checklist/nghiệm thu cập nhật. Các số liệu trên không chứng minh tải production hoặc hiệu quả lâm sàng.

### 5.3. Các lỗi phát hiện và sửa

- Nút CSV toàn bộ chưa được hiển thị; một đoạn tiếng Việt bị hỏng encoding.
- Proxy không giữ cổng Host, CORS thiếu origin 127.0.0.1:5180 khiến đăng nhập từ trình duyệt bị 403 dù HTTP smoke không có Origin vẫn đạt.
- Bữa ăn và reading có độ chính xác thời gian khác nhau làm lệch mốc +60 phút sát biên.
- Liên kết nhiều bữa thay đổi theo thứ tự nhập; đã thống nhất chọn bữa gần nhất phù hợp và tái liên kết.
- Gửi lại yêu cầu chuyển tiếp ghi đè timestamp; đã giữ mốc đầu và ghi alert ID/trạng thái chưa gửi ngoài vào audit.

## Chương 6. Đánh giá, giới hạn và hướng phát triển

### 6.1. Kết quả kỹ thuật

Project có luồng glucose–cảnh báo–khẩu phần–nhật ký–chuyên viên theo dõi, cùng quản trị tài khoản/phân công. Đợt hoàn thiện bổ sung CSV toàn bộ, ngữ cảnh trước ngủ, kiểm thử biên, hàng đợi Mobile, khung thông báo, quản trị catalog có phiên bản và công cụ vận hành/kiểm thử UI.

### 6.2. Điều kiện chưa thể tự xác nhận

- Phê duyệt quy tắc, nguồn thực phẩm và nội dung y tế bởi chuyên gia thực tế.
- Mở rộng 30–50 món có bản ghi nguồn được đối chiếu, không sao chép số liệu thiếu kiểm chứng.
- Gửi push/SMS/cuộc gọi thật với tài khoản và thiết bị đã cấp quyền.
- Kết nối SMBG/CGM qua SDK/API và thiết bị được phép sử dụng.
- Staging HTTPS có tên miền/máy chủ thực, CI remote và quy trình vận hành dài hạn.
- Nghiên cứu ML hoặc hiệu quả lâm sàng với dataset hợp pháp và thủ tục phù hợp.

### 6.3. Hướng bàn giao

Bàn giao mã nguồn, cấu hình mẫu, script kiểm thử, source manifest, báo cáo nghiệm thu và bản cài thử có checksum. Tài liệu 92 mục giữ riêng trạng thái đã xác minh, đã có mã và phụ thuộc bên ngoài. Các mục cần chữ ký chuyên môn hoặc thiết bị thật không được chuyển thành hoàn thành bằng cách sửa nhãn tài liệu.

### Tài liệu đối chiếu

- Nội bộ: SRS.md, ARCHITECTURE.md, USE_CASES.md, DEMO.md, TEST_REPORT.md và CHECKLIST_NGHIEM_THU_92_MUC.md trong thư mục docs.
- Expo Notifications: https://docs.expo.dev/versions/v54.0.0/sdk/notifications/
- Expo Push Service: https://docs.expo.dev/push-notifications/sending-notifications/
- USDA FoodData Central: https://fdc.nal.usda.gov/ ; dataset hiện chưa có mã nguồn cụ thể cho từng mẫu.
- Đây là nguồn kỹ thuật và mô tả dữ liệu; chưa phải danh mục tài liệu y khoa đã được giảng viên/chuyên gia duyệt.
