# Kiến trúc và dữ liệu

```mermaid
flowchart LR
  P[Mobile Expo - bệnh nhân] --> API[Spring Boot REST API :8080]
  D[Web React - bác sĩ / bệnh nhân] --> API
  API --> DB[(PostgreSQL + Flyway)]
  API --> N[FastAPI + OR-Tools :8001]
  N --> F[foods.json - dữ liệu có nguồn]
  S[Simulator - demo API] --> API
  API --> A[Rule-based Alert Engine]
  A --> DB
```

API được tổ chức theo controller → service → JDBC. Chọn modular monolith thay vì mang toàn bộ microservices nông nghiệp sang đồ án: một transaction lưu reading, cảnh báo và audit; triển khai ít thành phần và dễ chứng minh quyền truy cập. Không dùng MongoDB của Leafy. JDBC/Flyway thay cho ORM giúp migration SQL và quan hệ rõ ràng; vẫn dùng Spring Security và Bean Validation.

```mermaid
erDiagram
  users ||--o| patient_profiles : has
  users ||--o{ sessions : authenticates
  users ||--o{ care_assignments : clinician
  patient_profiles ||--o{ care_assignments : assigned
  patient_profiles ||--o{ glucose_targets : versions
  patient_profiles ||--o{ glucose_readings : records
  glucose_readings ||--o{ alerts : triggers
  glucose_targets ||--o{ alerts : evaluated_against
  glucose_targets ||--o{ meal_plans : constrains
  meal_plans ||--o{ meal_logs : actual_intake
  meal_logs ||--o{ meal_glucose_links : links
  glucose_readings ||--o{ meal_glucose_links : links
  users ||--o{ audit_logs : acts
```

## Data dictionary

| Nhóm | Trường và quy ước |
|---|---|
| users | ID, email unique, BCrypt password_hash, tên, role enum |
| sessions | SHA-256 token_hash, user_id, expires_at UTC |
| patient_profiles | tuổi, chiều cao cm, cân nặng kg, loại ĐTĐ, thuốc, bệnh nền, dị ứng. Dị ứng mã hóa bằng danh sách mã cách dấu phẩy như `soy` |
| glucose_targets | fasting_low/high, postmeal_high mg/dL; meal_carb_min/max gram, meal_kcal_min/max kcal; version, approved_by/at |
| glucose_readings | chuẩn mg/dL, original value/unit, measured_at, context FASTING/PRE_MEAL/POST_MEAL/RANDOM, source MANUAL/SMBG/CGM/SIMULATOR, quality VALID/SUSPECT, symptoms, needs_assistance, idempotency_key |
| alerts | reading_id, target_id, severity INFO/WARNING/CRITICAL, rule_code, status, message, escalated_at, resolved_by |
| meal_plans | patient/target FK, snapshot payload gồm món, gram, nguồn, lý do, tổng dinh dưỡng |
| meal_logs | plan FK, bắt đầu ăn, snapshot dinh dưỡng thực tế do server tính, ghi chú thuốc/vận động |
| meal_glucose_links | meal/reading FK, BEFORE/AFTER. Bản thử nghiệm gán một reading mới cho bữa gần nhất phù hợp; các bữa chồng cửa sổ cần chuyên gia rà soát |
| audit_logs | actor, patient, action, created_at |
| foods.json | carbohydrate khả dụng, kcal, protein, fat, fiber /100g phần ăn được; allergens, preparation, source/source_url. Chưa có food variants và GI đã kiểm chứng |

Thực phẩm được quản lý bằng tập JSON phiên bản trong Git, chưa phải bảng catalog/food_variants/food_sources có giao diện quản trị. Meal plan/log lưu snapshot nên không bị thay đổi khi tập thực phẩm được cập nhật.

## Luồng đo

```mermaid
sequenceDiagram
  participant Client as Web/Mobile
  participant API
  participant DB
  participant Rules as Alert Rules
  Client->>API: POST reading + token + idempotency key
  API->>API: Kiểm tra quyền, đơn vị, thời gian, nguồn, trùng
  API->>DB: INSERT reading
  API->>Rules: Giá trị chuẩn + mục tiêu + độ tin cậy
  Rules-->>API: Sự kiện hoặc không cảnh báo
  API->>DB: INSERT alert nếu cần, liên kết bữa, audit
  API-->>Client: Reading đã lưu
  Client->>API: GET alerts và readings (polling)
```

## Luồng khẩu phần

Backend lấy hồ sơ và mục tiêu mới nhất → kiểm tra phạm vi bệnh nền → gọi engine bằng mạng nội bộ → engine lọc dị ứng, tối ưu các tổ hợp với CP-SAT → xếp hạng theo độ lệch midpoint carb → trả tối đa 3 phương án. Không bịa số khi thiếu engine/nguồn. Khi ghi bữa, backend yêu cầu engine tính lại từ food ID và gram, đánh dấu lượng thực tế có nằm trong mục tiêu hay không; vẫn ghi nhận lượng đã ăn ngoài mục tiêu.

## Vận hành

Compose dùng PostgreSQL volume, healthcheck DB/engine và Nginx reverse proxy cho Web. H2 local không thay thế kiểm thử PostgreSQL trên môi trường triển khai. Không công bố hệ thống ra Internet bằng cấu hình demo. Các endpoint OpenAPI mở để hỗ trợ phát triển; cấu hình tắt trước khi triển khai công khai.

## Bổ sung kỹ thuật ngày 04/11/2026

### Schema và thành phần mới

V3 thêm notification_devices, notification_deliveries; V4 thêm food_catalog, food_catalog_versions. NotificationService dùng worker giới hạn retry và phân biệt ACCEPTED/PROVIDER_ACCEPTED/UNKNOWN. FoodCatalog overlay phiên bản SOURCE_REVIEWED lên catalog tham khảo; kế hoạch lưu snapshot để tính lại bữa cũ. Hàng đợi Mobile dùng SecureStore với khóa theo bệnh nhân. Health có liveness/readiness và metrics ADMIN.

Xem [nghiệm thu 92 mục](CHECKLIST_NGHIEM_THU_92_MUC.md) và [vận hành](VAN_HANH_VA_NGHIEM_THU.md).
