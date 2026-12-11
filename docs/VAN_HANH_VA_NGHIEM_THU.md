# Vận hành và nghiệm thu bản hoàn thiện

Ngày: 04/11/2026. Các lệnh dùng dữ liệu demo; không chạy smoke trên database bệnh nhân thật.

## Khởi động và xác minh

```powershell
$dockerCli="$env:LOCALAPPDATA/Programs/DockerDesktop/resources/bin/docker.exe"
powershell.exe -NoProfile -ExecutionPolicy Bypass -File scripts/build-validation.ps1 -DockerExecutable $dockerCli
powershell.exe -NoProfile -ExecutionPolicy Bypass -File scripts/verify-validation.ps1 -DockerExecutable $dockerCli
node scripts/monitor-services.mjs
node scripts/load-test.mjs
```

Web kiểm thử ở localhost:5180, API localhost:8089. Health liveness phản ánh tiến trình; readiness kiểm tra thêm database và Nutrition Engine. Nutrition down có thể khiến readiness DOWN, nhưng API lưu glucose/cảnh báo vẫn phải tiếp tục hoạt động. Metrics ở `/actuator/metrics` yêu cầu ADMIN; không công khai dữ liệu metrics hoặc log thô.

## Kiểm thử UI và client

```powershell
npm.cmd --prefix doctor-web ci
cd doctor-web
npx.cmd playwright install chromium
npx.cmd playwright test
cd ..
./doctor-web/node_modules/.bin/tsc.cmd shared/client.ts shared/offline-readings.ts --target ES2022 --module commonjs --outDir .cache/client-tests --skipLibCheck
node --test scripts/test-offline-readings.mjs
```

Fixture E2E tạo tài khoản riêng, chỉ dùng demo; tài khoản fixture được khóa sau kiểm thử. Trace/video lỗi có thể chứa token hoặc thông tin giả lập; không công khai cache/report thô. Kết quả pass không thay thế kiểm duyệt chuyên môn.

## Backup và diễn tập restore

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File scripts/backup-restore.ps1 -DockerExecutable $dockerCli -VerifyRestore
```

Script lưu dump và checksum vào thư mục data/backups đang bị Git ignore. Restore vào database tên ngẫu nhiên mới, không drop/ghi đè database có sẵn. Tạm dừng thao tác demo trong lúc đối chiếu số bản ghi để tránh ghi mới làm khác số lượng. Database restore được giữ để kiểm tra; xóa khi không còn cần phải là thao tác vận hành có chủ đích. Kiểm tra định kỳ khả năng đọc/restore, mã hóa nơi lưu và chính sách thời hạn giữ dữ liệu trước triển khai thật.

## Push và nhắc sau ăn

PUSH_ENABLED mặc định false. Để gửi thật, cần Expo project ID, development/native build và cấu hình FCM/APNs của chủ tài khoản. Cấu hình EXPO_PUSH_ACCESS_TOKEN qua secrets nếu Expo project bật push security. Không đưa service-account key vào Git hoặc EXPO_PUBLIC_*.

Trên Mobile → Hồ sơ, người dùng chủ động cấp quyền nhắc bữa ăn hoặc đăng ký push. Đặt EXPO_PUBLIC_EAS_PROJECT_ID trong môi trường build. Local reminder được hệ điều hành quản lý, không bảo đảm thời gian hiển thị tuyệt đối. Chế độ tiết kiệm pin, quyền và cài đặt thông báo có thể cản trở nhắc.

Trạng thái phân phối: PENDING → ACCEPTED (Expo cấp ticket) → PROVIDER_ACCEPTED (receipt hợp lệ). FAILED, UNKNOWN và CANCELLED được lưu riêng. PROVIDER_ACCEPTED không chứng minh thiết bị hiển thị hoặc bệnh nhân đã đọc. UNKNOWN khi timeout gửi không tự gửi lại mù quáng. Worker không tự thay đổi trạng thái cảnh báo lâm sàng. Không gửi live push cho bản ghi giả lập, nghi vấn hoặc cũ hơn 30 phút. Chưa có SMS/cuộc gọi thật.

Tài liệu kỹ thuật: [Expo Notifications SDK 54](https://docs.expo.dev/versions/v54.0.0/sdk/notifications/) và [gửi push/receipts](https://docs.expo.dev/push-notifications/sending-notifications/).

## Hàng đợi ngoại tuyến

Native lưu tối đa 20 reading trong SecureStore, tách bệnh nhân. Bản Web chỉ giữ bộ nhớ tạm. Dữ liệu giữ nguyên measuredAt/idempotencyKey qua retry. Timeout không xóa bản, lỗi 401/403/409 cần đăng nhập/đối chiếu rồi thử lại thủ công. Người dùng có thể xem xét xóa bản cục bộ sau khi kiểm tra lịch sử, vì server có thể đã nhận nhưng mất response. Hàng đợi không đồng nghĩa có cảnh báo trực tiếp khi không có mạng.

## APK thử nghiệm

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File scripts/build-mobile.ps1 -AllowDemoHttp
```

Mặc định build arm64-v8a và x86_64, API emulator 10.0.2.2:8089. Điện thoại thật cần tham số ApiUrl trỏ IP LAN của máy chạy Backend. Bản HTTP chỉ dùng demo, ký bằng khóa debug của template và không phát hành lên cửa hàng. Build production cần HTTPS, signing key do chủ dự án quản lý và kiểm thử thiết bị. Không chỉnh cấu hình debug thành bằng chứng production.

## HTTPS staging

Có cấu hình compose.https.yml và ops/Caddyfile. Cần tên miền DNS trỏ đúng máy chủ và mở cổng 80/443. Đặt TLS_DOMAIN và thông tin bootstrap/secrets phù hợp, sau đó dùng Compose cơ sở cùng override HTTPS. Override tắt demo và loại bỏ cổng truy cập HTTP trực tiếp của Web/API. Chưa có tên miền hoặc chứng chỉ chạy thực tế thì không đánh dấu J02 đạt.

## Hồ sơ nguồn thực phẩm

Quản trị → Quản lý nguồn thực phẩm có phiên bản. Số liệu nhập tính theo 100g phần ăn được, carbohydrate khả dụng. Lưu nháp trước; chỉ duyệt hồ sơ khi có mã bản ghi nguồn và lý do. Duyệt nguồn không phải phê duyệt lâm sàng. Engine kết hợp phiên bản SOURCE_REVIEWED với catalog tham khảo. Kế hoạch đã tạo giữ snapshot; bữa cũ không bị tính lại theo số liệu thực phẩm mới.

Không biết giống/độ chín thì lưu UNKNOWN. Không tự điền GI hoặc khoảng sai số chưa có bằng chứng. Dataset chưa được mở rộng 30–50 món bằng cách sao chép các biến thể cùng số liệu.

## Chốt bản nghiệm thu

```powershell
node scripts/source-manifest.mjs
```

Manifest gồm hash mã nguồn/cấu hình, loại dependencies, cache, môi trường và native generated folders. Nó không thay thế commit/tag. Chỉ chốt release khi các ca yêu cầu đã chạy trên đúng nguồn cuối, đã rà soát secrets và các mục cần bên ngoài có bằng chứng. Không dùng nhãn đạt của đợt 31/10–02/11 thay cho kết quả hiện tại.
