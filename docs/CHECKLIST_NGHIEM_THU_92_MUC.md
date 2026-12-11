# NGHIỆM THU 92 MỤC GLUCOCARE

Cập nhật: 04/11/2026. Trích tiêu chí từ PDF người dùng; trạng thái theo mã nguồn và bằng chứng thực thi của đợt này.

**ĐÃ XÁC MINH**: có bằng chứng trong phạm vi ghi rõ. **MỘT PHẦN**: còn thiếu bằng chứng/điều kiện. **CÓ MÃ, CHỜ THIẾT BỊ/DỊCH VỤ**: chưa được xem là gửi/chạy thật. **PHỤ THUỘC BÊN NGOÀI** và **CHƯA XÁC MINH** không tính hoàn thành.

Không quy đổi số mục thành phần trăm sẵn sàng lâm sàng hoặc production. Kết quả phải đối chiếu source manifest và báo cáo kiểm thử cuối.

## Thống kê trạng thái

| Trạng thái | Số mục |
|---|---:|
| CHƯA XÁC MINH | 3 |
| CÓ MÃ, CHỜ THIẾT BỊ/DỊCH VỤ | 5 |
| MỘT PHẦN | 31 |
| PHỤ THUỘC BÊN NGOÀI | 9 |
| ĐÃ XÁC MINH | 44 |

## Nhóm A

| Mã | Công việc | Trạng thái | Bằng chứng / phần còn lại |
|---|---|---|---|
| A01 (P0) | Dựng lại Docker Compose đủ bốn thành phần | MỘT PHẦN | Compose đã build và verify lại; phải chạy lại smoke sau khi chốt catalog V4. Xem TEST_REPORT.md. |
| A02 (P0) | Chạy lại Backend tests trên H2 | ĐÃ XÁC MINH | 52 JUnit H2, 0 failure/error ở lượt nguồn mới; .cache/final-backend.log. |
| A03 (P0) | Chạy Backend tests trên PostgreSQL riêng | CHƯA XÁC MINH | Đang chạy bộ mở rộng trên database PostgreSQL mới bằng scripts/test-postgres.ps1. |
| A04 (P0) | Chạy lại kiểm thử Python Nutrition Engine | ĐÃ XÁC MINH | 15 pytest đạt, gồm 6 ca cũ và chất lượng catalog/snapshot; kiểm tra lại nếu sửa engine. |
| A05 (P0) | Chạy lại Postman/Newman qua Nginx | CHƯA XÁC MINH | Cần chạy Newman trên source cuối, không dùng 24 request của đợt 02/11 thay thế. |
| A06 (P0) | Build Web và typecheck Mobile | MỘT PHẦN | Web build và Mobile typecheck đã chạy; cần đối chiếu lần cuối sau thay đổi UI/catalog. |
| A07 (P0) | Đánh dấu baseline bằng commit/tag và tài liệu | MỘT PHẦN | Có baseline-source.json và source-manifest.mjs; chưa có Git tag release cuối. |

## Nhóm B

| Mã | Công việc | Trạng thái | Bằng chứng / phần còn lại |
|---|---|---|---|
| B01 (P0) | Chuyển đổi mg/dL và mmol/L, giữ dữ liệu gốc | ĐÃ XÁC MINH | ApiIntegrationTest: 6.1 mmol/L →109.9 mg/dL, giữ original_unit/value. |
| B02 (P0) | Thời điểm đo, UTC và đầy đủ bối cảnh | ĐÃ XÁC MINH | Đã thêm BEDTIME vào API/Web/Mobile/filter; FinalAcceptanceTest kiểm UTC và thời điểm trước ngủ. |
| B03 (P0) | Idempotency khi gửi lại kết quả | ĐÃ XÁC MINH | ApiIntegrationTest bao phủ retry cùng/khác dữ liệu và hai request đồng thời. |
| B04 (P0) | Phân biệt source và quality, không giả kết nối thiết bị | ĐÃ XÁC MINH | Web/Mobile có nhãn MANUAL/SMBG/CGM/SIMULATOR và chất lượng; demo nêu rõ chưa có thiết bị thật. |
| B05 (P0) | Đối chiếu biểu đồ Web và Mobile | MỘT PHẦN | Hai biểu đồ cùng hợp đồng dữ liệu; cần đối chiếu ảnh/data native sau cài APK. |
| B06 (P0) | Đối chiếu thống kê toàn bộ bộ lọc | ĐÃ XÁC MINH | AdminAndHistoryTest: ba reading 65/110/190(SUSPECT), valid mean 87.5, low 1, target 50%; phân trang không thay thống kê. |
| B07 (P0) | Xuất trang hoặc toàn bộ CSV, giới hạn 10.000 | ĐÃ XÁC MINH | E2E tải glucose-filtered.csv có BOM/nội dung; JUnit kiểm 10.000 hợp lệ và 10.001 trả 422, không cắt ngầm. |
| B08 (P0) | Phân biệt tỷ lệ mẫu và CGM time-in-range | ĐÃ XÁC MINH | UI và tài liệu ghi rõ tỷ lệ bản ghi không phải CGM time-in-range; thống kê theo target hiện tại. |

## Nhóm C

| Mã | Công việc | Trạng thái | Bằng chứng / phần còn lại |
|---|---|---|---|
| C01 (P0) | Ngưỡng 53/54/69/70 mg/dL | ĐÃ XÁC MINH | AlertRulesTest có 53/54/69/70 và ngưỡng đúng bằng/cao hơn mục tiêu. |
| C02 (P0) | Tăng glucose theo bối cảnh và mục tiêu cá nhân | ĐÃ XÁC MINH | AlertRulesTest phân biệt PRE_MEAL/POST_MEAL/BEDTIME và WARNING thay vì mặc định cấp cứu; chuyên môn ở C08 còn chờ. |
| C03 (P0) | Dữ liệu quá khứ/nghi vấn không thành push trực tiếp | ĐÃ XÁC MINH | Historical/suspect test; NotificationDeliveryTest xác nhận không xếp live push cho bản cũ/nghi vấn. |
| C04 (P0) | Cảnh báo độc lập Nutrition Engine | ĐÃ XÁC MINH | NutritionOutageTest dùng kết nối thực thất bại; glucose vẫn lưu và LOW_LEVEL_1 vẫn tạo. |
| C05 (P0) | Vòng đời cảnh báo và vai trò | MỘT PHẦN | API lifecycle đã đạt; bộ E2E mở rộng đang kiểm UI chuyên viên resolve. |
| C06 (P0) | ACK không tự giải quyết cảnh báo | ĐÃ XÁC MINH | E2E bệnh nhân ACK hiển thị còn theo dõi và không có nút resolve; API chặn PATIENT/ADMIN resolve. |
| C07 (P0) | Chuyển tiếp có actor, đối tượng, thời gian và trạng thái | ĐÃ XÁC MINH | Test escalation ghi alert_id, actor, RECORDED_NOT_SENT; retry giữ timestamp đầu và một audit. |
| C08 (P0) | Chuyên gia phê duyệt rulebook và nội dung y khoa | PHỤ THUỘC BÊN NGOÀI | Cần chuyên gia ký duyệt rulebook và nội dung y tế; không thể thay bằng test phần mềm. |

## Nhóm D

| Mã | Công việc | Trạng thái | Bằng chứng / phần còn lại |
|---|---|---|---|
| D01 (P0) | Rà soát bảy thực phẩm, số liệu và nguồn | MỘT PHẦN | Đã kiểm schema/đơn vị 7 mẫu bằng test; chưa có mã nguồn cụ thể và chuyên gia đối chiếu toàn bộ số liệu. |
| D02 (P0) | Chuẩn hóa carbohydrate tổng/khả dụng và chất xơ | ĐÃ XÁC MINH | basis_grams=100 và AVAILABLE_TOTAL_MINUS_FIBER bắt buộc; sai định nghĩa bị từ chối. |
| D03 (P0) | Dị ứng soy và các dị ứng hỗ trợ | ĐÃ XÁC MINH | Pytest dị ứng và E2E bệnh nhân soy không có đậu phụ; gateway truyền dị ứng hiện hành. |
| D04 (P0) | Từ chối tư vấn cho bệnh nền không hỗ trợ | ĐÃ XÁC MINH | FinalAcceptanceTest: bệnh nền không hỗ trợ trả 422 trước khi gọi engine. |
| D05 (P0) | Chỉ dùng phiên bản mục tiêu đã phê duyệt hiện hành | ĐÃ XÁC MINH | FinalAcceptanceTest xác nhận request engine lấy khoảng carb từ phiên bản mới nhất đã duyệt. |
| D06 (P0) | Tối đa ba phương án CP-SAT hợp lệ có gram | ĐÃ XÁC MINH | Pytest tối ưu trả tối đa 3 phương án hợp lệ có gram; có giới hạn thời gian tìm kiếm, báo rõ khi chưa xét hết. |
| D07 (P0) | Vô nghiệm không tạo khẩu phần sai | ĐÃ XÁC MINH | Pytest infeasible trả danh sách rỗng; không bịa khẩu phần thay thế. |
| D08 (P0) | Backend tính lại macro, chống sửa tổng từ client | ĐÃ XÁC MINH | Backend gửi food ID/gram, tính lại qua engine; snapshot kế hoạch bảo vệ lịch sử khi catalog đổi. |
| D09 (P0) | Đổi gram cập nhật đúng năm thành phần dinh dưỡng | MỘT PHẦN | Đã có test tính gram và E2E đổi 111g; cần kết quả lượt UI mở rộng mới nhất. |

## Nhóm E

| Mã | Công việc | Trạng thái | Bằng chứng / phần còn lại |
|---|---|---|---|
| E01 (P0) | Lưu lượng ăn thực tế khác khuyến nghị | ĐÃ XÁC MINH | ApiIntegrationTest lưu 150g khác kế hoạch 100g, tổng do Backend tính; E2E lưu bữa thực tế. |
| E02 (P0) | Giờ bắt đầu bữa ăn và timezone | ĐÃ XÁC MINH | Đã chuẩn hóa giờ ăn và đo đến mili giây; test timezone/overlap đạt. |
| E03 (P0) | Liên kết BEFORE tại -30 phút tới bắt đầu ăn | ĐÃ XÁC MINH | InfrastructureRulesTest kiểm -1800/0 giây hợp lệ, -1801/+1 giây ngoài BEFORE. |
| E04 (P0) | Liên kết AFTER +60 tới +120 phút, xử lý chồng bữa | ĐÃ XÁC MINH | Test +3600/+7200 và ngoài biên; FinalAcceptanceTest chọn bữa gần nhất ở cả hai thứ tự nhập. |
| E05 (P0) | Liên kết ở cả hai thứ tự nhập meal/reading | ĐÃ XÁC MINH | ApiIntegrationTest và FinalAcceptanceTest bao phủ reading trước/sau tạo meal. |
| E06 (P0) | Ghi thuốc/vận động, không suy diễn nhân quả | ĐÃ XÁC MINH | Nhật ký lưu ghi chú thuốc/vận động; không có mô hình suy nhân quả từ ghi chú. |
| E07 (P0) | Phân biệt nhắc hiển thị và thông báo nền | CÓ MÃ, CHỜ THIẾT BỊ/DỊCH VỤ | Đã có lập lịch native theo quyền; chưa nghiệm thu nhắc khi app đóng trên thiết bị mục tiêu. |

## Nhóm F

| Mã | Công việc | Trạng thái | Bằng chứng / phần còn lại |
|---|---|---|---|
| F01 (P0) | Bệnh nhân A không truy cập dữ liệu B | ĐÃ XÁC MINH | API và E2E chặn truy cập A→B, gồm export; API quản trị/catalog/notification có kiểm quyền. |
| F02 (P0) | Phân biệt quyền chuyên môn và quản trị | ĐÃ XÁC MINH | API chặn ADMIN/PATIENT duyệt target/resolve; E2E bốn vai trò xác minh menu. |
| F03 (P0) | Đổi mật khẩu thu hồi phiên, kiểm trên thiết bị | MỘT PHẦN | API đổi mật khẩu thu hồi phiên đạt; cần kiểm native nhiều phiên/thiết bị. |
| F04 (P0) | Khóa tài khoản, vô hiệu phiên và audit lý do | ĐÃ XÁC MINH | AdminAndHistoryTest và smoke kiểm khóa/mở, lý do và phiên cũ không phục hồi. |
| F05 (P0) | Rà soát lộ token/thông tin y tế trong log/storage | MỘT PHẦN | Native SecureStore, push payload không chứa glucose/tên, tắt user mặc định sinh password log; chưa phải pentest tổng thể. |
| F06 (P0) | Phân công không trùng, kiểm quyền người chưa gán | ĐÃ XÁC MINH | Test cấp/gỡ phân công, không trùng; chuyên viên chưa gán bị từ chối. |

## Nhóm G

| Mã | Công việc | Trạng thái | Bằng chứng / phần còn lại |
|---|---|---|---|
| G01 (P1) | Cài/chạy Android thật và toàn bộ luồng | MỘT PHẦN | APK x86_64 đầu tiên build đạt; đang đóng gói arm64/x86 và kiểm emulator. Cần điện thoại thật để chốt mục này. |
| G02 (P1) | SecureStore, restart và phiên hết hạn trên native | CÓ MÃ, CHỜ THIẾT BỊ/DỊCH VỤ | Session store 3 test và queue 6 test; cần kiểm restart, storage và token trên native. |
| G03 (P1) | Menu và luồng Web theo bốn vai trò | ĐÃ XÁC MINH | 7 Playwright case đã chạy qua PATIENT/DOCTOR/NUTRITIONIST/ADMIN; ảnh trong cache E2E. |
| G04 (P1) | Figma design system nhất quán | PHỤ THUỘC BÊN NGOÀI | Có CSS hệ thống màu/khoảng cách; chưa có Figma URL/prototype trong tài khoản thiết kế. |
| G05 (P1) | Responsive desktop/tablet/điện thoại | ĐÃ XÁC MINH | Playwright đo không tràn trang ở 390/768/1440px; ảnh viewport đã lưu. Không coi là audit mọi màn hình. |
| G06 (P1) | Loading, empty, error và retry đủ màn hình | MỘT PHẦN | Có loading/empty/error/refresh và sync thủ công; chưa nghiệm thu đủ mọi màn hình/lỗi mạng. |
| G07 (P1) | Accessibility: contrast, label, hit-area, keyboard | MỘT PHẦN | Đã cải thiện contrast/focus/touch targets; chưa có audit accessibility đầy đủ/thiết bị hỗ trợ. |
| G08 (P1) | Mobile–Web đồng bộ cùng bệnh nhân/dữ liệu | MỘT PHẦN | Web/API xuyên suốt đạt; đồng bộ native–Web đang kiểm sau APK. |

## Nhóm H

| Mã | Công việc | Trạng thái | Bằng chứng / phần còn lại |
|---|---|---|---|
| H01 (P1) | Push thật tới thiết bị được cấp quyền | CÓ MÃ, CHỜ THIẾT BỊ/DỊCH VỤ | Có đăng ký Expo token, worker gửi; PUSH_ENABLED=false. Cần project, FCM/APNs và thiết bị cấp quyền để thử gửi thật. |
| H02 (P1) | Phân phối có receipt, tách khỏi event alert | CÓ MÃ, CHỜ THIẾT BỊ/DỊCH VỤ | Có ticket/receipt và state riêng; mock test không thay biên nhận nhà cung cấp thật. |
| H03 (P1) | Retry có giới hạn, backoff và chống trùng | MỘT PHẦN | Có unique alert/device, backoff, số lần thử, UNKNOWN không gửi mù; cần bổ sung fault test 429/5xx và nghiệm thu provider. |
| H04 (P1) | Nhắc sau ăn khi app không mở | CÓ MÃ, CHỜ THIẾT BỊ/DỊCH VỤ | Có quyền notification và schedule DATE, dọn lịch khi logout; chưa xác nhận khi app background/đóng. |
| H05 (P1) | Offline hiển thị trạng thái/thời điểm dữ liệu | ĐÃ XÁC MINH | Mobile hiển thị thời điểm cập nhật gần nhất, số chưa đồng bộ và cảnh báo dữ liệu cũ. |
| H06 (P1) | Queue không mất/nhân đôi khi kết nối lại | MỘT PHẦN | Queue 6 test đạt: mất response, restart adapter, account isolation, concurrency, lỗi storage, giữ conflict; cần native network toggle. |
| H07 (P1) | Dự phòng cảnh báo quan trọng và safety review | MỘT PHẦN | UI/hướng dẫn nêu không chờ app khi khẩn cấp, không bảo đảm delivery; cần safety review bởi người có trách nhiệm. |

## Nhóm I

| Mã | Công việc | Trạng thái | Bằng chứng / phần còn lại |
|---|---|---|---|
| I01 (P1) | Catalog 30–50 món Việt có nguồn và đơn vị | PHỤ THUỘC BÊN NGOÀI | Không tự bịa 30–50 món. Cần dataset có nguồn cụ thể và người kiểm duyệt; vẫn có 7 mẫu tham khảo. |
| I02 (P1) | Food variant, nguồn, giống/độ chín khi có bằng chứng | MỘT PHẦN | V4 có food/version, nguồn, biến thể UNKNOWN và trạng thái duyệt; chưa có dữ liệu giống/độ chín được kiểm nghiệm. |
| I03 (P1) | Chọn giống gạo/cách nấu/gram, cho phép không biết | MỘT PHẦN | Form catalog có cultivar UNKNOWN và gram trên meal; chưa nghiệm thu UI chọn giống gạo/cách nấu riêng cho bệnh nhân. |
| I04 (P1) | Confidence Score có rubric, không là xác suất lâm sàng | ĐÃ XÁC MINH | Rubric 25+25+20+20+10, test score 70/90, ghi rõ không phải xác suất y khoa. |
| I05 (P1) | Báo thiếu/sai số, không bịa GI hoặc carbohydrate | ĐÃ XÁC MINH | Metadata UNKNOWN và uncertainty UNKNOWN_NOT_QUANTIFIED; UI không bịa khoảng sai số/GI. |
| I06 (P1) | Web quản trị nguồn/duyệt, phiên bản và audit | MỘT PHẦN | Đã có V4, API/Web version DRAFT→SOURCE_REVIEWED, audit và snapshot; JUnit đạt, chờ UI replay cuối. |
| I07 (P1) | Giải thích target, nguồn, giới hạn và xếp hạng meal | ĐÃ XÁC MINH | Engine trả target, khoảng kcal, deviation score, source_status; UI có reason và nguồn từng món. |

## Nhóm J

| Mã | Công việc | Trạng thái | Bằng chứng / phần còn lại |
|---|---|---|---|
| J01 (P1) | GitHub Actions xanh cho commit bàn giao | CHƯA XÁC MINH | CI đã thêm browser/offline; chưa có URL run xanh cho commit cuối. |
| J02 (P1) | Staging HTTPS có chứng chỉ và proxy/CORS đúng | PHỤ THUỘC BÊN NGOÀI | Có compose.https.yml/Caddy, tắt demo và cổng HTTP; cần DNS/server và chứng chỉ thực. |
| J03 (P1) | Backup PostgreSQL và restore sang database sạch | ĐÃ XÁC MINH | backup-restore.ps1 đã tạo dump, checksum, restore DB mới và so sánh số bản ghi thành công. |
| J04 (P1) | Metrics, health, logs và phát hiện sự cố dịch vụ | MỘT PHẦN | Có liveness/readiness, ADMIN metrics, monitor script; chưa có kênh báo sự cố ngoài máy chủ. |
| J05 (P1) | P95, throughput và tỷ lệ lỗi ở tải mục tiêu | ĐÃ XÁC MINH | 100 GET summary, concurrency 5, 0 lỗi, P95 ~81.7ms ở lần lưu; phạm vi local, không chứng nhận production. |
| J06 (P1) | Simulator trả 404 ở production demo=false | MỘT PHẦN | DisabledDemoTest đạt; override HTTPS hardcodes DEMO_ENABLED=false; cần deployment check trên staging thật. |

## Nhóm K

| Mã | Công việc | Trạng thái | Bằng chứng / phần còn lại |
|---|---|---|---|
| K01 (P0) | UI E2E glucose–alert–meal–log–bác sĩ xem | MỘT PHẦN | Đã có suite UI glucose→alert→meal/log→chuyên viên; đang replay phần resolve/doctor xem meal mở rộng. |
| K02 (P0) | E2E hai bệnh nhân mục tiêu/dị ứng khác nhau | MỘT PHẦN | API/smoke A/B đạt, UI dùng fixture soy; cần final UI đối chiếu hai hồ sơ và native. |
| K03 (P0) | Fault demo khi Nutrition Engine dừng | MỘT PHẦN | Outage JUnit thực lỗi kết nối đạt; còn video demo khi dừng phụ trợ. |
| K04 (P0) | Biên glucose/thời gian/UTC | ĐÃ XÁC MINH | Test 53/54/69/70, -30/+60/+120 và lân cận; UTC, nanosecond→millisecond và overlap. |
| K05 (P0) | Simulator Start/Pause/Resume/Reset giữ dữ liệu khác | ĐÃ XÁC MINH | Simulator 7 test hiện có, JUnit reset giữ manual/meal/bệnh nhân khác; cần đối chiếu lượt client test cuối. |
| K06 (P0) | Đối chiếu test với nguồn/commit cuối | MỘT PHẦN | Có source manifest và log từng lượt; chưa chốt commit/tag và final matrix. |

## Nhóm L

| Mã | Công việc | Trạng thái | Bằng chứng / phần còn lại |
|---|---|---|---|
| L01 (P0) | Đồng bộ SRS, Architecture và Use Cases | MỘT PHẦN | Có tài liệu cũ và báo cáo 6 chương mới; đang đồng bộ SRS/Architecture/Use Cases với V3/V4. |
| L02 (P0) | Prototype Figma có luồng patient/doctor và trạng thái | PHỤ THUỘC BÊN NGOÀI | Chưa có Figma project/prototype URL; không thay HTML bằng tuyên bố đã có file Figma. |
| L03 (P0) | Báo cáo tốt nghiệp có giới hạn và đúng mẫu | MỘT PHẦN | Có báo cáo kỹ thuật 6 chương PDF/Markdown; cần thông tin sinh viên, giảng viên và mẫu trường để chốt báo cáo tốt nghiệp. |
| L04 (P0) | Slide vấn đề–giải pháp–kiến trúc–nghiệp vụ–test–demo | ĐÃ XÁC MINH | Đã tạo slide PDF 9 trang; nội dung giới hạn và số test theo lượt đã ghi nhận, có nguồn Markdown chỉnh sửa. |
| L05 (P0) | Video MP4 thao tác thực dự phòng | MỘT PHẦN | Playwright đang ghi video thao tác thực; còn xuất MP4 và đối chiếu nguồn cuối. |
| L06 (P0) | APK có checksum, cài/chạy được trên máy demo | MỘT PHẦN | Bản APK đầu build đạt; script đang đóng gói arm64/x86_64 và checksum; còn cài/chạy kiểm chứng. |
| L07 (P0) | Seed giả lập A/B và đủ vai trò, không có dữ liệu thật | ĐÃ XÁC MINH | DemoData có A/B, bác sĩ/admin; test dùng fixture riêng, không xóa/reset database để chuẩn hóa demo. |
| L08 (P0) | Dry-run 15 bước và phương án fallback | MỘT PHẦN | Có DEMO.md 15 bước và test xuyên suốt; chưa có ký duyệt dry-run toàn bộ trên native/Web bản cuối. |
| L09 (P0) | Release archive, commit/tag, cấu hình và license dữ liệu | MỘT PHẦN | Có cấu hình mẫu, scripts và manifest; chưa có commit/tag/gói release cuối, còn điều kiện bên ngoài. |

## Nhóm M

| Mã | Công việc | Trạng thái | Bằng chứng / phần còn lại |
|---|---|---|---|
| M01 (P2) | SMBG/CGM thật có SDK/API hợp lệ và kiểm thiết bị | PHỤ THUỘC BÊN NGOÀI | Cần thiết bị SMBG/CGM và SDK/API được phép sử dụng; không dựng kết nối giả. |
| M02 (P2) | ML có dataset hợp pháp và đánh giá độc lập/calibration | PHỤ THUỘC BÊN NGOÀI | Cần dataset hợp pháp, chia nhóm bệnh nhân và protocol đánh giá; chưa huấn luyện mô hình giả để gắn nhãn hoàn tất. |
| M03 (P2) | Nghiên cứu hiệu quả lâm sàng có thủ tục đạo đức | PHỤ THUỘC BÊN NGOÀI | Cần chuyên gia, quy trình đạo đức và nghiên cứu; test phần mềm không thay được đánh giá lâm sàng. |
| M04 (P2) | Vận hành dài hạn, bảo mật/pháp lý/sự cố | PHỤ THUỘC BÊN NGOÀI | Cần đơn vị vận hành, hạ tầng thật và quy trình bảo mật/pháp lý/sự cố dài hạn. |

## Điều kiện bên ngoài cần cung cấp

- Expo project/FCM/APNs và thiết bị đã cấp quyền để kiểm tra push thật.
- Điện thoại Android/iOS mục tiêu để nghiệm thu ngoài emulator.
- Tên miền và staging server để cấp chứng chỉ HTTPS thực tế.
- Nguồn thực phẩm cụ thể và chuyên gia có trách nhiệm duyệt quy tắc/dataset.
- Quyền remote repository/CI, thông tin sinh viên/giảng viên và mẫu báo cáo của trường.
- SDK/API thiết bị được phép sử dụng, dataset hợp pháp và thủ tục nghiên cứu cho P2.
