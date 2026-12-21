# Backend — SmartShip

Hệ thống backend theo kiến trúc Microservices cho ứng dụng giao hàng SmartShip. Hỗ trợ khách hàng (`SENDER`) tạo đơn, tính cước, thanh toán VNPay, theo dõi vị trí thời gian thực và hỏi đáp trợ lý AI; tài xế (`DRIVER`) nhận đơn, cập nhật trạng thái, quản lý ví thưởng; quản trị viên (`ADMIN`) duyệt hồ sơ, cấu hình giá, voucher, thông báo và tri thức chatbot.

## Công nghệ

| Thành phần | Công nghệ |
|---|---|
| Runtime và Framework | Java 17, Spring Boot 3.5.13, Spring Cloud Gateway 2025.0.2 |
| Cơ sở dữ liệu quan hệ | PostgreSQL 16 + PostGIS (`shipment-service`), PostgreSQL 16 + pgvector (`chatbot-service`) |
| Cơ sở dữ liệu NoSQL & Cache | MongoDB 7 (`location-service`), Redis 7 (JWT blacklist, rate-limit, GPS pub/sub, lịch sử chat) |
| Hàng đợi sự kiện | RabbitMQ 3.13 (Topic Exchange `smartship.events` + Dead Letter Queue) |
| Xác thực và phân quyền | Spring Security (`DaoAuthenticationProvider`), JWT Access/Refresh Token, Gateway RBAC + HMAC `X-Gateway-Signature` |
| Tài liệu API & Kiểm dữ liệu | Bean Validation (`jakarta.validation`), OpenAPI 3, Swagger UI tập trung tại `api-gateway` |
| Dịch vụ ngoài & AI | Spring AI 1.1.0 (Groq LLM + ONNX Embedding), Mapbox APIs, VNPay, Google Cloud Storage, Firebase FCM |
| Hạ tầng & Kiểm thử | Docker Compose (multi-stage Dockerfile), JUnit 5, Mockito, MockMvc |

## Kiến trúc dịch vụ

Toàn bộ traffic từ client chỉ đi qua **API Gateway (`:8080`)**. Các dịch vụ nội bộ và cơ sở dữ liệu nằm trong mạng riêng `smartship-net`; các endpoint `/internal/**` bị chặn hoàn toàn tại Gateway và yêu cầu `X-Internal-Secret`.

| Service | Cổng nội bộ | Cơ sở dữ liệu / Hạ tầng | Chức năng chính |
|---|---:|---|---|
| `api-gateway` | `8080` *(công khai)* | Redis | Reverse proxy, verify JWT, kiểm tra RBAC tập trung, rate-limit, CORS, Swagger UI gộp |
| `auth-service` | `8081` | PostgreSQL (`user_db`), Redis, RabbitMQ | Đăng ký, đăng nhập (`DaoAuthenticationProvider`), cấp/làm mới/thu hồi JWT, seed Admin |
| `user-service` | `8082` | PostgreSQL (`user_profiles_db`), RabbitMQ, GCS | Hồ sơ người dùng, duyệt/khóa tài xế, hạng thành viên, điểm thưởng, upload ảnh |
| `shipment-service` | `8083` | PostgreSQL + PostGIS (`shipment_service_db`), RabbitMQ, GCS, VNPay | Vòng đời đơn hàng, thanh toán VNPay (HMAC-SHA512), ví tài xế, voucher, thống kê |
| `location-service` | `8084` | MongoDB (`smartship_location`), Redis | Cập nhật GPS tài xế, phát trực tiếp qua WebSocket STOMP (`/ws-location`), kiểm tra geofence |
| `notification-service` | `8085` | PostgreSQL (`notification_service_db`), RabbitMQ, Firebase FCM | Thông báo đẩy FCM, hộp thư cá nhân, chiến dịch khuyến mãi |
| `routing-service` | `8086` | Mapbox Directions & Optimization | Tính khoảng cách, thời gian, cước vận chuyển nâng cao và tối ưu lộ trình |
| `chatbot-service` | `8087` | PostgreSQL + pgvector (`chatbot_db`), Redis, Groq LLM | Trợ lý ảo RAG đa lượt, quản trị tri thức cho Admin |

## Chạy dự án

Yêu cầu: **Docker Desktop** (bắt buộc). Nếu muốn chạy unit test trực tiếp ngoài Docker, cần thêm **JDK 17 trở lên**.

1. Sao chép `.env.example` thành `.env` tại thư mục gốc:

   ```powershell
   # Windows PowerShell
   Copy-Item .env.example .env
   ```

   ```bash
   # Linux / macOS
   cp .env.example .env
   ```

2. Sinh 3 khóa bí mật riêng biệt (>= 32 bytes) cho `JWT_SECRET`, `GATEWAY_SHARED_SECRET`, `INTERNAL_SERVICE_SECRET` và dán vào `.env`:

   ```powershell
   # Windows PowerShell
   "JWT_SECRET","GATEWAY_SHARED_SECRET","INTERNAL_SERVICE_SECRET" | ForEach-Object { $b = New-Object byte[] 48; [System.Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($b); "$_=$([Convert]::ToBase64String($b))" }
   ```

   ```bash
   # Linux / macOS
   for k in JWT_SECRET GATEWAY_SHARED_SECRET INTERNAL_SERVICE_SECRET; do echo "$k=$(openssl rand -base64 48)"; done
   ```

   Điền thêm mật khẩu DB/MongoDB/Redis/RabbitMQ và các khóa ngoài (`GROQ_API_KEY`, `MAPBOX_ACCESS_TOKEN`, `VNPAY_TMN_CODE`, `VNPAY_HASH_SECRET`, `GCP_*`). Xem hướng dẫn từng biến trong [.env.example](.env.example).

3. Đặt 2 file khóa dịch vụ vào thư mục `secrets/` (xem hướng dẫn chi tiết cách tải tại [secrets/README.md](secrets/README.md)):
   - `secrets/firebase-config.json`
   - `secrets/gcp-service-account.json`

4. Build, khởi chạy toàn bộ hệ thống và nạp dữ liệu mẫu:

   ```powershell
   # Lần đầu (hoặc sau khi sửa code Java / pom.xml)
   docker compose up -d --build

   # Nạp dữ liệu mẫu (tài khoản đủ role, đơn hàng, voucher, ví, GPS, tri thức chatbot)
   .\data-seed\run-seed.ps1
   ```

   *(Trên Linux / macOS: chạy `./data-seed/run-seed.sh` thay cho `run-seed.ps1`.)*

Các lần chạy sau (không sửa code):

```powershell
docker compose up -d
```

Nếu muốn mở thêm cổng PostgreSQL, MongoDB, Redis và RabbitMQ UI ra máy host để debug bằng pgAdmin / DBeaver / MongoDB Compass, ghép thêm file dev override:

```powershell
docker compose -f docker-compose.yml -f docker/docker-compose.dev.yml up -d
```

| Địa chỉ | Nội dung |
|---|---|
| `http://localhost:8080/swagger-ui.html` | Swagger UI tập trung cho toàn bộ 7 microservices |
| `http://localhost:8080/actuator/health` | Trạng thái hoạt động của API Gateway |
| `http://localhost:15672` | RabbitMQ Management UI *(chỉ mở khi chạy kèm `docker-compose.dev.yml`)* |
| `127.0.0.1:5434` | PostgreSQL Core — user `smartship` *(chỉ mở ở chế độ dev, tránh đụng cổng `5432` cục bộ)* |
| `127.0.0.1:5435` | PostgreSQL Vector (`chatbot_db`) — user `smartship_vector` *(chỉ mở ở chế độ dev)* |
| `127.0.0.1:27017` | MongoDB (`smartship_location`) *(chỉ mở ở chế độ dev)* |
| `127.0.0.1:6379` | Redis *(chỉ mở ở chế độ dev)* |

## Lệnh thường dùng

| Lệnh | Công dụng |
|---|---|
| `docker compose up -d --build` | Build lại image và khởi chạy toàn bộ 13 container |
| `docker compose up -d` | Khởi chạy nhanh bằng image đã build sẵn |
| `docker compose -f docker-compose.yml -f docker/docker-compose.dev.yml up -d` | Chạy chế độ dev (mở thêm cổng DB, Redis, RabbitMQ UI) |
| `docker compose ps` | Kiểm tra trạng thái và healthcheck các container |
| `docker compose logs -f api-gateway auth-service` | Xem log thời gian thực của service |
| `docker compose down` | Dừng và xóa container (giữ nguyên dữ liệu trong volume) |
| `docker compose down -v` | Dừng container và xóa sạch dữ liệu volume để khởi tạo lại từ đầu |
| `.\data-seed\run-seed.ps1` | Nạp dữ liệu mẫu idempotent trên Windows PowerShell |
| `./data-seed/run-seed.sh` | Nạp dữ liệu mẫu idempotent trên Linux / macOS |
| `.\auth-service\mvnw.cmd -f .\auth-service\pom.xml test` | Chạy unit test của 1 service cụ thể (thay tên thư mục tương ứng) |

Chạy toàn bộ 51 unit tests của cả 8 microservices (Windows PowerShell):

```powershell
foreach ($svc in @("api-gateway","auth-service","user-service","shipment-service","routing-service","location-service","notification-service","chatbot-service")) {
    & ".\$svc\mvnw.cmd" -f ".\$svc\pom.xml" test
    if ($LASTEXITCODE -ne 0) { break }
}
```

## Xác thực và phân quyền

### Luồng hoạt động

1. Client gọi `POST http://localhost:8080/auth/login` với `phoneNumber` và `password`.
2. `auth-service` xác thực qua Spring Security `DaoAuthenticationProvider` (BCrypt cost 12 + kiểm tra trạng thái tài khoản `ACTIVE`/`PENDING`/`LOCKED`), trả về `token` (Access Token, mặc định 30 phút) và `refreshToken` (7 ngày).
3. Các request tiếp theo gửi kèm header `Authorization: Bearer <token>`.
4. `api-gateway` xác thực chữ ký JWT, kiểm tra danh sách thu hồi trên Redis, đối chiếu ma trận RBAC (`PUBLIC`, `SENDER`, `DRIVER`, `ADMIN`), xóa mọi header định danh giả từ client rồi chuyển tiếp kèm chữ ký HMAC `X-Gateway-Signature` xuống downstream service.
5. Khi đăng xuất (`POST /auth/logout`) hoặc đổi mật khẩu (`PUT /auth/me/password`), token cũ bị thu hồi ngay trên Redis.

### Tài khoản mẫu (sau khi chạy data-seed)

Gọi đăng nhập thử bằng Swagger hoặc HTTP:

```http
POST http://localhost:8080/auth/login
Content-Type: application/json

{ "phoneNumber": "0901000001", "password": "SmartShip@123" }
```

Tất cả tài khoản mẫu dùng chung mật khẩu **`SmartShip@123`** (chi tiết xem thêm tại [data-seed/README.md](data-seed/README.md)):

| User ID | Số điện thoại | Vai trò | Trạng thái | Mục đích test |
|---:|---|---|---|---|
| `101` | `0901000001` | `ADMIN` | `ACTIVE` | Quản trị toàn hệ thống, duyệt tài xế, quản lý voucher/settings/RAG |
| `102` | `0902000001` | `SENDER` | `ACTIVE` | Khách hàng hạng `DIAMOND` (có đơn `101` chờ thanh toán, `105` chờ đánh giá) |
| `103` | `0902000002` | `SENDER` | `ACTIVE` | Khách hàng hạng `SILVER` (dùng test chống IDOR với đơn của user `102`) |
| `104` | `0903000001` | `DRIVER` | `ACTIVE` | Tài xế đã duyệt, ví có `250.000đ`, có đơn `103`/`104` và GPS Quận 1 |
| `105` | `0903000002` | `DRIVER` | `PENDING` | Test đăng nhập bị chặn `403 ACCOUNT_PENDING` và Admin duyệt tài xế |
| `106` | `0903000003` | `DRIVER` | `LOCKED` | Test đăng nhập bị chặn `403 ACCOUNT_LOCKED` |

### Kiểm thử nhanh trên Swagger UI

1. Mở **<http://localhost:8080/swagger-ui.html>**.
2. Chọn **1. Auth Service** ở dropdown góc trên bên phải -> chạy `POST /auth/login` -> copy trường `token`.
3. Bấm nút **Authorize** -> dán chuỗi `token` (không cần tiền tố `Bearer `) -> bấm **Authorize**.
4. Chuyển sang các service khác trong dropdown để gọi trực tiếp các API theo đúng quyền của tài khoản đang dùng.

### Dữ liệu mẫu đi kèm

- **Voucher:** `WELCOME15K`, `SMARTSHIP30` (đang hoạt động); `EXPIRED2025` (hết hạn); `SOLDOUT10K` (hết lượt).
- **Đơn hàng:** ID `101`–`106` phủ đủ trạng thái `WAITING_PAYMENT`, `PENDING`, `ACCEPTED`, `PICKED_UP`, `DELIVERED`.
- **WebSocket vị trí:** Kết nối `ws://localhost:8080/ws-location`, gửi `Authorization: Bearer <token>` trong STOMP `CONNECT`, đăng ký `/topic/driver/{driverId}`.

## Cấu trúc dự án

```text
SmartShip_backend/
├─ api-gateway/           Cổng vào duy nhất (:8080), JWT/RBAC, rate-limit, Swagger UI
├─ auth-service/          Xác thực DaoAuthenticationProvider, JWT, refresh/logout
├─ user-service/          Hồ sơ người dùng, duyệt tài xế, hạng & điểm thưởng
├─ shipment-service/      Đơn hàng, PostGIS, VNPay, ví tài xế, voucher, cron job
├─ location-service/      GPS tài xế (MongoDB TTL), Redis Pub/Sub, STOMP WebSocket
├─ notification-service/  Thông báo đẩy FCM, hộp thư, chiến dịch khuyến mãi
├─ routing-service/       Tính cước, giờ cao điểm/ngày lễ, Mapbox Directions & Optimization
├─ chatbot-service/       Trợ lý ảo RAG (Spring AI + Groq + pgvector + Redis)
├─ docker/                Script khởi tạo DB (PostGIS, pgvector, MongoDB) & dev override
├─ data-seed/             Script và dữ liệu mẫu cho toàn bộ database
├─ secrets/               Thư mục chứa khóa Firebase/GCS (gitignored, xem secrets/README.md)
├─ docker-compose.yml     Cấu hình khởi chạy toàn bộ hạ tầng và 8 microservices
└─ .env.example           Mẫu biến môi trường kèm hướng dẫn tạo/lấy từng khóa
```

Tài liệu chi tiết từng phần: [.env.example](.env.example) · [secrets/README.md](secrets/README.md) · [docker/README.md](docker/README.md) · [data-seed/README.md](data-seed/README.md).

## Xử lý sự cố

| Vấn đề | Cách xử lý |
|---|---|
| `openssl` không chạy được trên PowerShell | Dùng lệnh PowerShell thuần có sẵn trong mục **Chạy dự án** hoặc trong [.env.example](.env.example). |
| pgAdmin báo sai mật khẩu ở cổng `5432` | Máy có PostgreSQL cục bộ chiếm cổng `5432`. Chạy kèm `docker/docker-compose.dev.yml` và kết nối vào cổng `5434` (user `smartship`) hoặc `5435` (user `smartship_vector`, DB `chatbot_db`). |
| Gọi API trực tiếp cổng `8081`–`8087` bị `403` | Hệ thống chặn truy cập trực tiếp bỏ qua Gateway. Luôn gọi qua `http://localhost:8080`. |
| Tài xế mới đăng nhập bị `403 ACCOUNT_PENDING` | Tài khoản `DRIVER` mặc định chờ duyệt. Đăng nhập `ADMIN` và gọi `PUT /users/admin/drivers/{userId}/approve`. |
| Gọi `/chatbot/ask` chưa có kiến thức SmartShip | Chạy lại `.\data-seed\run-seed.ps1` sau khi `api-gateway` và `chatbot-service` đã khởi động xong để nạp vector vào `pgvector`. |
| Thanh toán VNPay báo lỗi cấu hình | Điền `VNPAY_TMN_CODE` và `VNPAY_HASH_SECRET` từ email VNPay Sandbox vào `.env`, rồi chạy `docker compose up -d shipment-service`. |
| Sửa code Java nhưng container chưa cập nhật | Chạy lại với cờ `--build` (vd: `docker compose up -d --build auth-service`). |
