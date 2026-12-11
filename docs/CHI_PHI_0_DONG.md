# Phương án không sử dụng dịch vụ trả phí

Áp dụng theo yêu cầu người dùng ngày 04/11/2026. Không mua dịch vụ, không thêm thẻ, không nâng gói, không bật billing hoặc trial có thể tự tính phí để hoàn thành checklist.

| Nhu cầu | Phương án thực hiện | Giới hạn |
|---|---|---|
| Backend/database/Web/engine | Chạy trên máy hiện có với Docker Compose hoặc H2 local | Không thuê VPS/database/cloud; dùng tài nguyên máy hiện có |
| APK Android | Expo prebuild + Gradle local + emulator Android | Không dùng EAS Build trả phí, không mua tài khoản store |
| Test | JUnit, pytest, Playwright, Newman, adb | Chạy local, báo cáo lưu local |
| Video/báo cáo/slide | Playwright/adb, FFmpeg và PDF trên máy | Không dùng dịch vụ thiết kế/chuyển đổi trả phí |
| Nhắc sau ăn | Lập lịch notification trên thiết bị Android sau khi cấp quyền | Không cần server gửi SMS hoặc mua dịch vụ nhắc |
| Push Android | Có thể dùng Expo Push Service và FCM thuộc nhóm không thu phí | Cần chủ tài khoản cung cấp cấu hình, kiểm tra gói Spark; không tự nâng Blaze/bật billing |
| CI | Standard ubuntu-latest cho repository public; local nếu private | Workflow tự bỏ qua repo private, không upload artifact hoặc dùng Actions cache lưu trên cloud |
| Backup | pg_dump + restore database riêng và checksum local | Chủ dự án tự chọn nơi giữ bản sao an toàn; không mua cloud storage |
| HTTPS staging | Cấu hình Caddy sẵn, dùng hạ tầng/tên miền đã có hoặc phương án miễn phí được chủ tài khoản cung cấp | Chưa có DNS/server thì giữ trạng thái chờ; không tự mua domain/VPS |
| SMS/cuộc gọi ngoài ứng dụng | Không tích hợp nhà cung cấp thu phí trong đợt này | Giữ trạng thái chưa làm; thao tác gọi trực tiếp trên điện thoại theo gói của người dùng không phải dịch vụ do project mua |
| iOS/phát hành cửa hàng | Giữ hướng dẫn và mã nguồn | Không mua Apple Developer/Google Play để đánh dấu nghiệm thu |

## Căn cứ giá dịch vụ khi chọn phương án

- [Expo Push FAQ](https://docs.expo.dev/push-notifications/faq/) nêu gửi thông báo qua Expo Push Service không thu phí. Cloud build EAS là dịch vụ khác; đợt này build APK hoàn toàn local.
- [Firebase pricing](https://firebase.google.com/pricing) liệt kê Cloud Messaging không thu phí và gói Spark không yêu cầu phương thức thanh toán. Không kích hoạt sản phẩm có billing hoặc nâng Blaze để đáp ứng checklist.
- [GitHub Actions billing](https://docs.github.com/en/billing/concepts/product-billing/github-actions) nêu standard hosted runners cho public repository miễn phí; larger runners và lưu trữ có quy định riêng. Workflow này không chọn larger runners, không dùng cache/upload artifact cloud và có điều kiện chặn chạy hosted job trên repo private.

Các điều kiện cần chuyên gia, thiết bị/SDK hợp pháp hoặc nguồn dữ liệu vẫn phải có bằng chứng thực tế; ngân sách bằng không không được thay bằng dữ liệu/chữ ký hoặc kết nối thiết bị giả.
