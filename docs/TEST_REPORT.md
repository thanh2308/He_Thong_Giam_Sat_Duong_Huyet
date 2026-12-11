# Báo cáo kiểm thử GlucoCare

Ngày kiểm tra gần nhất: **02/11/2026** (mục 9). Các mục trước giữ bằng chứng ngày 31/10/2026. Phạm vi là đồ án với dữ liệu giả lập, không phải đánh giá hiệu quả lâm sàng.

## 1. Môi trường và nguyên tắc

- Backend: Java 17, Spring Boot 3.5.9; H2 local và PostgreSQL 16 chạy bằng Docker.
- Web: React/Vite/TypeScript; kiểm tra build và thao tác trên trình duyệt.
- Mobile: Expo SDK 54; typecheck và export Web. Chưa xác nhận chạy native Android/iOS.
- Nutrition Engine: Python 3.12, FastAPI và OR-Tools CP-SAT.
- Database PostgreSQL cho JUnit là `glucocare_test`, tách khỏi database demo `glucocare`.
- Compose kiểm thử dùng project `glucocare-validation`, cổng Web 5180, API 8089 và PostgreSQL loopback 55432; không thay thế H2 local.

## 2. Kết quả tự động đã xác nhận

Bảng dưới ghi bằng chứng các đợt trước. Kết quả hoàn thiện demo nằm tại mục 8, kết quả Compose/PostgreSQL mới nhất tại mục 9; không dùng số test cũ thay cho lần chạy mới.

| Nhóm | Kết quả | Phạm vi bằng chứng |
|---|---|---|
| AlertRulesTest | 6 đạt | Ngưỡng/bối cảnh trong đặc tả, dữ liệu nghi vấn, nhu cầu hỗ trợ, bản ghi quá khứ |
| InfrastructureRulesTest | 3 đạt | Chuẩn hóa JDBC timestamp, biên thời gian liên kết, cửa sổ thử sai đăng nhập |
| ApiIntegrationTest | 17 đạt | Xác thực, RBAC, đơn vị, retry, gửi đồng thời, mục tiêu, cảnh báo, hồ sơ, đổi mật khẩu và nhật ký |
| AdminAndHistoryTest | 6 đạt | Quyền ADMIN, khóa/mở, thu hồi phiên, phân công, bộ lọc và thống kê |
| NutritionOutageTest | 1 đạt | Kết nối dinh dưỡng thực thất bại nhưng glucose/cảnh báo vẫn hoạt động |
| DisabledDemoTest | 1 đạt | Người dùng có token vẫn không dùng được simulator khi demo tắt |
| Toàn bộ JUnit trên H2 | 34 đạt | NutritionGateway mock trong một số ca tích hợp dinh dưỡng; outage dùng kết nối thật thất bại |
| Toàn bộ JUnit trên PostgreSQL thật | 34 đạt | Cùng bộ test, migration V1/V2, database test riêng |
| Nutrition Engine pytest | 6 đạt | Tính theo gram, dị ứng, dữ liệu thiếu/sai, lời giải thỏa ràng buộc và vô nghiệm |
| HTTP smoke local | 11 nhóm đạt | Spring Boot gọi FastAPI thật; tạo/cập nhật tài khoản bệnh nhân và đổi mật khẩu |
| Web build | Đạt | TypeScript và Vite production build |
| Mobile typecheck | Đạt ở lần chạy đã ghi nhận | Cần chạy lại nếu tiếp tục thay đổi mã Mobile |
| Mobile export Web | Đạt ở lần chạy đã ghi nhận | Không thay thế kiểm thử native |
| Client session store | 3 test đạt | Thứ tự xóa/lưu token, phản hồi muộn và phục hồi sau lỗi storage bằng adapter kiểm thử |
| Postman collection qua Newman | 24 request, 25 assertion đạt | Có cả workflow quản trị; không phải kiểm thử tải |
| HTTP admin/history smoke | 6 nhóm đạt | Chạy trực tiếp và qua Nginx; tạo chuyên viên giả lập rồi khóa sau kiểm thử |
| OpenAPI | Đạt | Endpoint quản trị/lịch sử mới và bearer scheme hiện diện trong tài liệu chạy thực tế |
| Nginx Windows 1.28.0 | `nginx -t` và 3 kiểm tra proxy đạt | Dùng server block của project, thay root/listen/upstream theo môi trường local |
| HTTP smoke qua Nginx Windows | 11 nhóm đạt | Đi qua proxy 127.0.0.1:5181 và Backend/FastAPI local |

Không cộng 34 test H2 và 34 test PostgreSQL thành các tình huống khác nhau: đó là cùng bộ test thực thi với hai hệ quản trị. Các nhóm HTTP cũng không phải đánh giá lâm sàng.

## 3. Các lỗi đã xử lý trong đợt tiếp tục

1. **Timestamp khác nhau giữa driver:** chuẩn hóa `java.sql.Timestamp` và `OffsetDateTime` về OffsetDateTime UTC trước khi trả map dữ liệu; so sánh retry theo instant thay vì chuỗi hiển thị.
2. **Retry bỏ qua triệu chứng/nhu cầu hỗ trợ:** so sánh toàn bộ các trường nghiệp vụ của reading. Cùng key nhưng thay triệu chứng, nhu cầu hỗ trợ, nguồn, đơn vị hoặc giá trị phải bị từ chối.
3. **Hai request đồng thời tạo sự kiện trùng:** khóa ghi theo hồ sơ bệnh nhân trong transaction; kiểm thử đồng thời xác nhận chỉ một reading và một alert.
4. **Quyền resolve quá rộng:** chỉ DOCTOR/NUTRITIONIST được phân quyền được kết thúc cảnh báo đã xác nhận; ADMIN không mặc nhiên có quyền chuyên môn.
5. **Sai biên do làm tròn phút:** dùng Duration chính xác cho cửa sổ trước/sau ăn; điểm ngay sau lúc bắt đầu ăn không bị hiểu nhầm là trước ăn.
6. **Cửa sổ hạn chế đăng nhập không khởi động lại:** hết 15 phút bắt đầu cửa sổ mới; có test clock để kiểm tra mà không phải chờ thật.
7. **Khác biệt transaction trong test PostgreSQL:** ca cố tình vi phạm unique constraint được đặt cuối transaction kiểm thử; không dùng tiếp transaction đã bị PostgreSQL abort.
8. **Windows khóa JAR đang chạy:** dừng đúng tiến trình Backend của project trước khi đóng gói lại; package thành công sau khi giải phóng file. Đây là lỗi đóng gói trong môi trường, không phải lỗi test nghiệp vụ.

## 4. Thao tác Web đã thực hiện

- Đăng nhập bác sĩ và tải bệnh nhân theo phân công.
- Tạo gợi ý, thay lượng cơm và lưu bữa ăn trong phiên làm việc trước.
- Cập nhật cân nặng của hồ sơ kiểm thử và thấy dữ liệu sau lưu thay đổi.
- Tạo tài khoản/hồ sơ bệnh nhân mới với mục tiêu phiên bản 1; hồ sơ mới xuất hiện và được chọn trong danh sách của bác sĩ tạo.
- Đăng nhập quản trị; tạo chuyên viên giả lập, thêm/gỡ phân công và xác nhận tài khoản giả lập ở trạng thái đã khóa trên giao diện.
- Chọn bộ lọc MANUAL trong lịch sử; đối chiếu thống kê từ response API và dữ liệu hiển thị, tổng 30 bản ghi tại lần thử.
- Web/Mobile xử lý 401 của phiên hiện tại bằng cách xóa trạng thái phiên; logout vẫn xóa dữ liệu trên client khi API lỗi. Native token persistence được xếp hàng và có điều kiện theo token cũ để không xóa token đăng nhập mới.
- Ảnh tham khảo: [đăng nhập](images/login.png), [dinh dưỡng](images/nutrition.png), [quản lý bệnh nhân](images/patient-management.png), [quản trị](images/admin-management.png), [bộ lọc lịch sử](images/reading-filters.png).

Thao tác trình duyệt hiện là kiểm tra trực tiếp, chưa phải bộ E2E UI tự động đầy đủ.

## 5. Docker/Nginx và các bước cần hoàn tất ở đợt 31/10/2026

**Cập nhật 02/11/2026:** toàn stack Compose đã build và kiểm thử HTTP thành công; xem mục 9. Sự cố dung lượng bên dưới là bằng chứng lịch sử.

Không xem việc có Dockerfile hoặc file cấu hình Nginx là bằng chứng vận hành.

- PostgreSQL 16: đã chạy healthy; 34 JUnit trên PostgreSQL đã đạt. Docker sau đó được dừng do dung lượng ổ C quá thấp.
- Build toàn bộ Compose: **chưa đạt do môi trường**. Ổ C được đo còn 0 GB trống; Docker trả lỗi EOF/read-only filesystem và dừng giữa quá trình tải/build image. Không đánh dấu Backend/Web/Nutrition container đã chạy thành công.
- `nginx -t` trên Windows: **đạt**. Script dùng nguyên server block của project và thay ba thông số theo máy chạy: cổng, thư mục Web build và địa chỉ Backend.
- Kiểm tra `/`, SPA fallback `/nested/spa/route`, API 401 dạng JSON, Cache-Control và security header: **3 kiểm tra đạt**.
- Phát hiện và sửa header `X-Content-Type-Options` bị lặp từ cả Spring/Nginx; proxy ẩn header upstream rồi đặt một giá trị ở Nginx.
- HTTP smoke qua Nginx Windows: **11 nhóm đạt**. Kết quả này không chứng minh Docker DNS `backend`, network Compose hoặc container Web đã vận hành.
- GitHub Actions: đã có matrix H2/PostgreSQL trong workflow; chưa xác nhận workflow remote chạy đạt.

Lần thử tiếp theo khi ổ C có khoảng 2,8 GB trống vẫn không đủ để chốt toàn bộ build. Lệnh build đã được dừng, nhưng đóng Docker CLI không bảo đảm BuildKit ngừng ghi layer ngay; Docker Desktop sau đó được dừng khi xác nhận không có container khác ngoài project kiểm thử đang chạy. Không xóa image/volume hoặc dữ liệu người dùng. Script kiểm thử hiện yêu cầu tối thiểu 6 GB trống trước khi bắt đầu, ngưỡng dự phòng 2 GB và không tự chạy lại khi thiếu dung lượng. Log còn ghi nhận tải artifact Maven bị gián đoạn trong quá trình dừng build; không xem đó là lỗi nghiệp vụ Backend đã được kiểm thử riêng.

## 6. Lệnh tái lập

```powershell
# H2: không đặt TEST_DATABASE_* hoặc trỏ về database H2 test
./scripts/maven.ps1 -f backend/pom.xml test

# PostgreSQL: chỉ dùng database test, không dùng database bệnh nhân thật
$env:TEST_DATABASE_URL='jdbc:postgresql://localhost:55432/glucocare_test'
$env:TEST_DATABASE_USER='glucocare'
# Đặt TEST_DATABASE_PASSWORD từ môi trường cục bộ, không commit secret
./scripts/maven.ps1 -f backend/pom.xml test

npm --prefix doctor-web run build
npm --prefix mobile-app run typecheck
cd nutrition-engine
.venv/Scripts/python.exe -m pytest -q
```

```powershell
# Tại thư mục gốc, khi services đã sẵn sàng
node scripts/smoke.mjs
$env:API_URL='http://localhost:5180/api/v1'
node scripts/smoke.mjs
docker compose -p glucocare-validation -f compose.yml -f compose.validation.yml exec -T web nginx -t
```

Kiểm tra Nginx khi Docker chưa dùng được, với Backend local đã chạy:

```powershell
./scripts/windows-proxy.ps1
node scripts/check-proxy.mjs
$env:API_URL='http://127.0.0.1:5181/api/v1'
node scripts/smoke.mjs
# Dừng đúng proxy kiểm thử của project
./scripts/windows-proxy.ps1 -Stop
```

Kiểm tra API mới và logic bảo vệ phiên trên client:

```powershell
node scripts/admin-smoke.mjs
node scripts/check-openapi.mjs
./doctor-web/node_modules/.bin/tsc.cmd shared/session-store.ts --target ES2022 --module commonjs --outDir .cache/auth-tests --skipLibCheck
node --test scripts/test-session-store.mjs
```

Ba test token dùng storage adapter kiểm thử để kiểm tra race condition; không chứng nhận Expo SecureStore trên phần cứng. Workflow CI đã có bước chạy chúng, nhưng chưa xác nhận GitHub Actions remote thực thi.

Script tải bản Nginx đã chỉ định từ nginx.org về thư mục cache của project; không thay cấu hình Nginx/Docker toàn máy. Khi ổ C đầy, đặt npm cache/TEMP của lệnh kiểm thử sang ổ D thay vì xóa dữ liệu người dùng.

Smoke test tạo bản ghi và tài khoản giả lập. Không chạy trên database thật. Báo cáo JUnit được tạo lại tại [Surefire reports](../backend/target/surefire-reports/) sau mỗi lần chạy; dữ liệu build này thường không được commit.

## 7. Giới hạn chưa được đánh giá

FCM/SMS/cuộc gọi, CGM thật, offline queue, native Android/iOS, hiệu quả lâm sàng, nguồn thực phẩm đã được chuyên gia duyệt, độ trễ push, tải lớn, backup/restore và hệ thống nhiều replica chưa được chứng nhận bởi các kết quả trên. Cảnh báo deprecated của thư viện Python và việc không ghi được pytest cache trong môi trường cũ không làm các assertion thất bại; cần dọn quyền cache khi chuẩn hóa môi trường phát triển.

## 8. Đợt hoàn thiện theo DEMO.md — 31/10/2026

| Kiểm tra mới nhất | Kết quả |
|---|---|
| Maven package + toàn bộ JUnit H2 | 37 test, 0 lỗi, 0 bỏ qua; JAR đã đóng gói lại và khởi động |
| Simulator client | 7/7: sáu điểm, Pause/tiếp tục, request đang gửi, retry cùng khóa, lỗi refresh, hai mức hạ, dispose khi đổi hồ sơ/phiên |
| HTTP smoke với Backend/FastAPI thật | 13/13 nhóm; chạy lại sau khi khởi động JAR cuối |
| HTTP admin/history | 6/6 nhóm; phân công, thu hồi phiên, khóa/mở, thống kê, audit |
| OpenAPI | Đạt kiểm tra endpoint và bearer scheme |
| Session store | 3/3 test concurrency đạt |
| Nutrition Engine | 6/6 pytest; tắt cache provider để không phụ thuộc quyền thư mục cache |
| Web | TypeScript + Vite production build đạt, 35 module |
| Mobile | TypeScript typecheck đạt; không coi là kiểm thử native |

Thay đổi chính:

- Tách điều khiển simulator khỏi vòng render/polling của Web, chỉ cho một request đang xử lý. Pause không bỏ qua điểm đã được Backend nhận; retry giữ cùng run ID, timestamp và step. Lỗi refresh sau lưu không phát lại điểm đã được nhận.
- Unmount hoặc đổi bệnh nhân/phiên dừng timer và bỏ cập nhật UI đến muộn; request đã gửi vẫn có thể được Backend ghi nhận.
- Bổ sung nút đặt giờ ăn demo lùi 150 phút và chọn bữa để mốc simulator khớp chính xác. Kiểm thử API xác nhận liên kết các điểm 0/2/3/4 và retry không tạo trùng.
- Reset dùng cùng khóa hàng hồ sơ với ghi glucose; kiểm thử giữ MANUAL/SMBG/CGM, nhật ký và dữ liệu của bệnh nhân khác.
- Profile local dùng DEMO_ENABLED với mặc định true, có test cấu hình xác nhận false thực sự được áp dụng. DisabledDemoTest vẫn kiểm tra API trả 404 khi tắt.
- Mở rộng HTTP smoke kiểm tra timeline, liên kết trước/sau ăn, yêu cầu chuyển tiếp, Reset và phiên bản mục tiêu. CI đã thêm 7 test simulator, chưa xác nhận CI remote.
- Cập nhật DEMO.md thành hướng dẫn 15 bước, đủ bốn tài khoản, chuẩn bị/kiểm thử/khắc phục lỗi và giới hạn đúng với mã nguồn.

Trình duyệt đã kiểm chứng:

- Đăng nhập bác sĩ, chọn A; Start → Pause ở 1/6 → Tiếp tục tới 6/6, lần đo cuối 128 mg/dL, không bỏ điểm.
- Tạo 3 gợi ý cho hồ sơ giả lập “Bệnh nhân demo trình duyệt”; đổi cơm 175g xuống 150g: tổng hiển thị từ 52,5g carb / 599 kcal thành 46,5g / 568 kcal.
- Nút đặt giờ nhanh đổi từ 20:32 về 18:02. Sau lưu, Backend trả 46,51g carb / 568,2 kcal và nhật ký có ghi chú kiểm chứng.
- Chọn bữa 18:02 trong simulator, phát đủ 6/6; nhật ký có BEFORE 112 tại 18:02 và AFTER 158/174/151 tại 19:02/19:32/20:02, không liên kết điểm +30/+150 phút.
- Sửa cấu trúc label để nút đặt giờ và trường thời gian có tên accessibility độc lập. Web build lại đạt sau thay đổi cuối.

Một lượt thử locator đầu bị gián đoạn khi trang đổi, sau đó chạy lại có bằng chứng UI đầy đủ như trên. Lỗi proxy 500 lúc vừa mở JAR xảy ra trước khi Spring sẵn sàng; sau khi Backend khởi động, đăng nhập và toàn bộ HTTP smoke đạt. Không bấm Reset trên A để tránh xóa dữ liệu demo sẵn có; Reset đã được kiểm chứng qua JUnit và HTTP trên fixture riêng. Kiểm thử cấu hình local được chạy lại riêng và đạt sau chỉnh null-safety.

Maven trong sandbox ban đầu không truy cập được repository; chạy ngoài sandbox dùng cache của tài khoản hiện tại đã thành công. Debugger không build được qua đường Maven mặc định, nên ứng dụng được mở từ JAR vừa kiểm thử bằng debugger với classpath tường minh. Web, Backend và Nutrition được giữ chạy local để tiếp tục demo.

Không chạy lại PostgreSQL, toàn stack Docker, Postman hoặc native Android/iOS trong đợt này. Các số liệu cũ ở mục 2 được giữ như bằng chứng lịch sử, không tính thành kết quả chạy mới. Một cảnh báo deprecated của thư viện Python còn tồn tại, không làm assertion thất bại.

## 9. Hoàn tất kiểm thử Compose — 02/11/2026

Ổ C trước build còn khoảng 22,7 GB; sau build và kiểm thử còn khoảng 17,3 GB. Docker Desktop được khởi động bằng CLI tại vị trí cài theo tài khoản người dùng. Không xóa image, volume hoặc dữ liệu để giải phóng dung lượng.

| Kiểm tra thực hiện mới | Kết quả và phạm vi |
|---|---|
| Build và chạy toàn stack | Đạt: PostgreSQL 16.15, Nutrition Engine, Backend và Web trong project `glucocare-validation`; DB/engine healthy |
| Migration | Flyway V1/V2 áp dụng thành công trên database demo của stack |
| JUnit với cấu hình PostgreSQL | 37 test, 0 failure, 0 error, 0 skip; 7 lớp. Các ca tích hợp dùng database riêng `glucocare_validation_test`; các ca unit/cấu hình không truy cập DB |
| Nginx trong container | `nginx -t` đạt; 3 kiểm tra SPA fallback, API 401 JSON và header đạt |
| HTTP trực tiếp API 8089 | 13/13 nhóm smoke và 6/6 nhóm quản trị/lịch sử đạt |
| HTTP qua Nginx 5180 | 13/13 nhóm smoke và 6/6 nhóm quản trị/lịch sử đạt; xác nhận proxy tới Backend và Backend gọi Nutrition Engine thật trong network Compose |
| OpenAPI trực tiếp Backend | Đạt endpoint quản trị/lịch sử và bearer scheme |
| Postman qua Nginx, replay bằng Newman 6.2.3 | 24 request, 25 assertion; 0 lỗi |
| Client session store | Biên dịch lại và đạt 3/3 test |
| Simulator client | Biên dịch lại và đạt 7/7 test |
| Mobile | TypeScript typecheck đạt; chưa kiểm thử native |

Đã thêm [script xác minh stack](../scripts/verify-validation.ps1): chờ health Backend, kiểm tra cấu hình Nginx trong container, kiểm tra proxy, chạy smoke/quản trị trực tiếp và qua Nginx, rồi kiểm tra OpenAPI. Script dừng khi một kiểm tra thất bại và khôi phục các biến API_URL/PROXY_URL cùng thư mục làm việc sau khi chạy.

Đã sửa [script build](../scripts/build-validation.ps1): giữ process handle để Windows PowerShell đọc đúng exit code sau khi polling. Lần đầu Docker đã build/start thành công nhưng script báo lỗi vì ExitCode null; sau sửa, chạy lại từ cache trả exit code 0. Hai script nhận `-DockerExecutable` để dùng đường dẫn CLI khi Docker chưa có trên PATH.

Tái lập tại thư mục gốc khi Docker Desktop đã chạy, `.env` có cấu hình demo và đủ dung lượng:

```powershell
# Nếu Docker đã có trên PATH, bỏ tham số -DockerExecutable.
$dockerCli = "$env:LOCALAPPDATA/Programs/DockerDesktop/resources/bin/docker.exe"
./scripts/build-validation.ps1 -DockerExecutable $dockerCli
# Nếu mật khẩu demo khác mặc định, đặt DEMO_PASSWORD khớp cấu hình Compose.
./scripts/verify-validation.ps1 -DockerExecutable $dockerCli
npm exec --yes --cache .cache/npm -- newman run postman/GlucoCare.postman_collection.json --env-var baseUrl=http://127.0.0.1:5180/api/v1
```

JUnit được chạy trong build-stage image của Backend (`docker build --target build -t glucocare-validation-backend-tests ./backend`), trên network `glucocare-validation_default`, với TEST_DATABASE_URL trỏ `jdbc:postgresql://postgres:5432/glucocare_validation_test`. Database kiểm thử được tạo riêng; không chạy JUnit trên database demo `glucocare`. Báo cáo XML của lần này nằm trong `.cache/junit-postgres/`, log trong `.cache/junit-postgres.log`; JSON Newman trong `.cache/postman-validation.json`. Các đầu ra cache không được commit và có thể chứa thông tin phiên demo.

Stack được giữ chạy để tiếp tục demo: Web http://localhost:5180, API http://localhost:8089. Các script HTTP/Postman tạo dữ liệu giả lập và giữ bản ghi phục vụ audit. Không xem số nhóm trực tiếp và qua proxy là những tình huống nghiệp vụ khác nhau.

Đợt này chưa chạy lại pytest độc lập, H2, Expo export hoặc thao tác UI trình duyệt. Web đã được production build trong Dockerfile. GitHub Actions remote, Android/iOS, tải lớn và các giới hạn ở mục 7 vẫn chưa được xác nhận. Newman phát cảnh báo deprecated từ dependency; toàn bộ assertion vẫn đạt.
