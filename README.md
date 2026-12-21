# SmartShip v2 — Hệ thống Giao nhận Thông minh

Nền tảng giao nhận hàng hóa đa nền tảng kết nối **Người gửi hàng (Sender)**, **Đối tác tài xế (Driver)** và **Quản trị viên (Admin)**. Hệ thống được xây dựng theo kiến trúc **Microservices (Spring Boot 3.5)** định tuyến tập trung qua **API Gateway**, tích hợp theo dõi GPS thời gian thực (STOMP WebSocket + Redis Pub/Sub), tối ưu lộ trình (Mapbox), thanh toán trực tuyến (VNPay), trò chuyện bảo mật (Firebase Custom Token + Firestore Security Rules) và trợ lý ảo AI (RAG với `pgvector` + Groq LLM).

---

## Mục lục

- [Giao diện hệ thống (Screenshots)](#giao-diện-hệ-thống-screenshots)
- [Kiến trúc hệ thống](#kiến-trúc-hệ-thống)
- [Công nghệ sử dụng](#công-nghệ-sử-dụng)
- [Tính năng nổi bật](#tính-năng-nổi-bật)
- [Cấu trúc thư mục](#cấu-trúc-thư-mục)
- [Hướng dẫn cài đặt & khởi chạy](#hướng-dẫn-cài-đặt--khởi-chạy)
- [Tài khoản demo (Seed Data)](#tài-khoản-demo-seed-data)
- [Kiểm thử (Testing)](#kiểm-thử-testing)

---

## Giao diện hệ thống (Screenshots)

### Luồng Người gửi (Sender Flow)
*Đặt đơn nhanh chóng, ước tính cước tự động, thanh toán VNPay và theo dõi tài xế trực tiếp trên bản đồ.*

| Đăng nhập hệ thống | Chọn địa chỉ vận chuyển | Chi tiết gói hàng | Theo dõi đơn hàng |
|:---:|:---:|:---:|:---:|
| <img src="screenshot/1789635790525_186156117467684517_3027660837223229236_cb30af9d1f5a48e13c6ea0276f45bfdf.jpg" width="200" alt="Đăng nhập"> | <img src="screenshot/1789635790269_186156117467684517_3027660837223229236_c0fd7a876e3a720c045863b435a81c4a.jpg" width="200" alt="Tạo đơn"> | <img src="screenshot/1789635790236_186156117467684517_3027660837223229236_2b0056b10387f0c4314de9169dcfc164.jpg" width="200" alt="Thông tin hàng"> | <img src="screenshot/1789635790427_186156117467684517_3027660837223229236_25857b579da3874c96e3cee1a1ff17bb.jpg" width="200" alt="Theo dõi"> |
| *Xác thực JWT* | *Ghim vị trí chính xác* | *Mô tả & ảnh kiện hàng* | *Theo dõi hành trình* |

### Luồng Tài xế (Driver Flow)
*Nhận đơn lân cận theo khoảng cách PostGIS, tối ưu đa điểm giao, quản lý thu nhập & ví rút tiền.*

| Trực tuyến nhận đơn | Định vị & lộ trình | Tương tác khách hàng | Cập nhật trạng thái |
|:---:|:---:|:---:|:---:|
| <img src="screenshot/1789635790491_186156117467684517_3027660837223229236_c51ca906a4aea9ab2468e15db7b94feb.jpg" width="200" alt="Trực tuyến"> | <img src="screenshot/1789635790388_186156117467684517_3027660837223229236_945a972985fd43990616cc7e29074a2b.jpg" width="200" alt="Lộ trình"> | <img src="screenshot/1789635790351_186156117467684517_3027660837223229236_bfb1c81941631df40d76e492bad0834c.jpg" width="200" alt="Thông báo"> | <img src="screenshot/1789635790310_186156117467684517_3027660837223229236_5897c26a4535898a73c7bac7ffb08554.jpg" width="200" alt="Lấy hàng"> |
| *Quét đơn lân cận* | *Lộ trình tối ưu* | *Chat & thông báo* | *Xác nhận lấy/giao* |

### Trợ lý ảo SmartShip AI (RAG)
<img src="screenshot/1789635790194_186156117467684517_3027660837223229236_d53cdb750d6fd010a306026b1e0133a7.jpg" width="250" alt="SmartShip AI">

*Hỗ trợ giải đáp tự động dựa trên kho tri thức nội bộ (`pgvector`) do Admin cập nhật theo thời gian thực.*

---

## Kiến trúc hệ thống

Toàn bộ lưu lượng từ client đi qua duy nhất **API Gateway (`:8080`)**. Các microservice bên dưới chỉ giao tiếp trong mạng nội bộ `smartship-net`, xác thực danh tính qua chữ ký HMAC-SHA256 (`X-Gateway-Signature`) và chặn hoàn toàn đường dẫn `/internal/**` từ bên ngoài.

```mermaid
flowchart LR
    subgraph Clients["Ứng dụng Client"]
        Mobile["Flutter Mobile App<br/>(Sender & Driver)"]
        Admin["React Admin Web<br/>(Vite + Leaflet + Recharts)"]
    end

    GW["API Gateway (:8080)<br/>JWT · RBAC · Rate Limit · HMAC Sign"]

    subgraph Services["Spring Boot Microservices (smartship-net)"]
        Auth["auth-service (:8081)"]
        User["user-service (:8082)"]
        Ship["shipment-service (:8083)"]
        Loc["location-service (:8084)"]
        Noti["notification-service (:8085)"]
        Route["routing-service (:8086)"]
        Bot["chatbot-service (:8087)"]
    end

    subgraph Infra["Hạ tầng Dữ liệu & Messaging"]
        PG["PostgreSQL 16 + PostGIS"]
        PGV["PostgreSQL 16 + pgvector"]
        Mongo["MongoDB 7"]
        Redis["Redis 7.2"]
        MQ["RabbitMQ 3.13"]
    end

    subgraph External["Dịch vụ Bên thứ ba"]
        FB["Firebase (Auth · Firestore · FCM)"]
        GCS["Google Cloud Storage"]
        MB["Mapbox API"]
        VN["VNPay Sandbox"]
        Groq["Groq LLM API"]
    end

    Mobile --> GW
    Admin --> GW
    Mobile -. "Chat (Custom Token)" .-> FB

    GW --> Auth & User & Ship & Loc & Noti & Route & Bot

    Auth --> PG & Redis & MQ & FB
    User --> PG & MQ & GCS
    Ship --> PG & MQ & GCS & VN
    Loc --> Mongo & Redis
    Noti --> PG & MQ & FB
    Route --> MB
    Bot --> PGV & Redis & Groq
```

### Danh sách Microservices

| Service | Port nội bộ | Trách nhiệm chính |
|---|---|---|
| `api-gateway` | `8080` *(public)* | Định tuyến REST & WebSocket, xác thực JWT Access Token, kiểm tra RBAC, Rate Limiting (Redis), ký header `X-Gateway-Signature`, gộp Swagger UI (`/swagger-ui.html`). |
| `auth-service` | `8081` | Đăng ký/đăng nhập (`BCrypt`), phát hành cặp Access (30p) + Refresh Token (7 ngày) xoay vòng, blacklist `jti` khi đăng xuất/đổi mật khẩu, cấp Firebase Custom Token (`POST /auth/firebase-token`). |
| `user-service` | `8082` | Hồ sơ người dùng, upload ảnh lên GCS (kiểm tra magic-byte), nộp KYC tài xế (`PUT /users/me/kyc`), phê duyệt/từ chối/khóa tài xế, hệ thống tích điểm & hạng thành viên (`BRONZE` → `DIAMOND`). |
| `shipment-service` | `8083` | Vòng đời 8 trạng thái đơn hàng, quét đơn lân cận bằng PostGIS `ST_Distance`, khóa bi quan khi nhận đơn (`FOR UPDATE`), thanh toán VNPay (HMAC-SHA512 + IPN), voucher, ví tài xế, thống kê & bản đồ giám sát. |
| `location-service` | `8084` | Lưu lịch sử GPS tài xế vào MongoDB, phát tọa độ real-time qua Redis Pub/Sub & STOMP WebSocket (`/ws-location`, xác thực JWT), kiểm tra phụ phí vùng (Haversine geofence). |
| `notification-service` | `8085` | Lắng nghe sự kiện RabbitMQ, gửi push notification qua Firebase Cloud Messaging (FCM), gửi chiến dịch khuyến mãi theo phân khúc và quản lý hộp thư thông báo in-app. |
| `routing-service` | `8086` | Tích hợp Mapbox Directions & Optimization, tính cước động theo loại xe, giờ cao điểm, ngày lễ và vùng phụ phí. |
| `chatbot-service` | `8087` | Trợ lý AI RAG sử dụng `pgvector` + Groq LLM, lưu lịch sử hội thoại trên Redis và cho phép Admin quản trị kho tri thức. |

---

## Công nghệ sử dụng

- **Backend:** Java 17, Spring Boot 3.5, Spring Cloud Gateway, Spring Security, Spring Data JPA, Spring AMQP (RabbitMQ), Spring WebSocket (STOMP), Firebase Admin SDK, Google Cloud Storage SDK.
- **Cơ sở dữ liệu & Hạ tầng:** PostgreSQL 16 + PostGIS, PostgreSQL 16 + `pgvector`, MongoDB 7.0, Redis 7.2, RabbitMQ 3.13, Docker & Docker Compose.
- **Admin Web (`smartship-admin`):** React 19, Vite 8, React Router 7, Axios (tự động refresh token đồng thời theo hàng đợi), Leaflet / React-Leaflet, Recharts, Vitest + React Testing Library + MSW.
- **Mobile App (`flutter/myapp_new`):** Flutter (Dart 3.11+), Provider, `flutter_map`, `geolocator`, `stomp_dart_client`, `firebase_core`, `firebase_auth`, `cloud_firestore`, `firebase_messaging`, `flutter_inappwebview`.
- **Tích hợp bên thứ ba:** Mapbox API, VNPay Sandbox, Firebase (Auth, Firestore, FCM), Google Cloud Storage, Groq API.

---

## Tính năng nổi bật

- **Bảo mật nhiều lớp (Defense in Depth):**
  - Chỉ mở duy nhất cổng API Gateway `:8080`; chặn hoàn toàn `/internal/**` từ bên ngoài.
  - Access Token + Refresh Token rotation, thu hồi phiên tức thì trên Redis khi logout, đổi mật khẩu hoặc khóa tài khoản.
  - Chat 1-1 trên Firestore được bảo vệ bằng **Firebase Custom Token** (`POST /auth/firebase-token`) kết hợp bộ quy tắc [firestore.rules](firestore.rules) (chỉ cho phép 2 thành viên trong phòng đọc/ghi, tin nhắn append-only, chặn đọc trộm chéo phòng).
  - Không hardcode API key/token trong mã nguồn (`MAPBOX_ACCESS_TOKEN`, `VITE_MAPBOX_TOKEN`, `--dart-define=MAPBOX_TOKEN`).
- **Quy trình duyệt KYC tài xế hoàn chỉnh:** Tài xế tải ảnh CCCD, bằng lái, cà vẹt và thông tin xe qua `PUT /users/me/kyc`; Admin xem đủ giấy tờ và **Phê duyệt** (`ACTIVE`), **Từ chối kèm lý do** (`REJECTED`) hoặc **Khóa/Mở khóa** (`LOCKED`).
- **Theo dõi trực tiếp & Bản đồ giám sát:** Tài xế phát tọa độ GPS định kỳ; Người gửi theo dõi trực tiếp qua STOMP WebSocket và Admin giám sát đơn đang di chuyển/cảnh báo trễ trên Live Monitoring.
- **Định giá động & Hạng thành viên:** Admin cấu hình cước cơ bản, hệ số từng loại xe, phụ phí giờ cao điểm/ngày lễ, voucher và tự động nâng hạng thành viên (`BRONZE` → `DIAMOND`).
- **SmartShip AI (RAG):** Admin thêm/sửa/xóa quy định trên web và đồng bộ vector ngay vào `pgvector` để chatbot trả lời bám sát chính sách thực tế.

---

## Cấu trúc thư mục

### Cấu trúc thư mục & Tài liệu hướng dẫn chi tiết

| Phân hệ / Tài liệu | Đường dẫn | Mô tả |
|---|---|---|
| **Hướng dẫn cài đặt Backend (chi tiết)** | [SmartShip_backend/README.md](SmartShip_backend/README.md) | Cài đặt môi trường, Docker Compose, chạy từng service & vận hành Backend |
| **Hướng dẫn lấy Credentials (Firebase & GCS)** | [SmartShip_backend/secrets/README.md](SmartShip_backend/secrets/README.md) | Cách tạo và đặt `firebase-config.json`, `gcp-service-account.json` |
| **Hướng dẫn nạp dữ liệu mẫu (Seed Data)** | [SmartShip_backend/data-seed/README.md](SmartShip_backend/data-seed/README.md) | Script nạp dữ liệu demo cho PostgreSQL, MongoDB & Chatbot |
| **Cấu hình Docker & DB Init** | [SmartShip_backend/docker/README.md](SmartShip_backend/docker/README.md) | Khởi tạo PostGIS, `pgvector` và MongoDB |
| **Admin Web (`smartship-admin`)** | [smartship-admin/README.md](smartship-admin/README.md) | Thông tin ứng dụng quản trị React + Vite |
| **Mobile App (`flutter/myapp_new`)** | [flutter/myapp_new/README.md](flutter/myapp_new/README.md) | Thông tin ứng dụng di động Flutter |
| **Firestore Security Rules** | [firestore.rules](firestore.rules) | Bộ quy tắc bảo mật Firestore cho tính năng Chat 1-1 |

```text
SmartShip_v2/
├── SmartShip_backend/          # Spring Boot Microservices & Docker Compose (xem SmartShip_backend/README.md)
│   ├── api-gateway/            # Cổng vào duy nhất (:8080)
│   ├── auth-service/           # Xác thực JWT & Firebase Custom Token
│   ├── user-service/           # Hồ sơ, KYC tài xế, Loyalty Tiers
│   ├── shipment-service/       # Đơn hàng, VNPay, Voucher, Ví, Analytics
│   ├── location-service/       # GPS (MongoDB) & STOMP WebSocket
│   ├── notification-service/   # FCM Push & Chiến dịch khuyến mãi
│   ├── routing-service/        # Mapbox Routing & Tính cước động
│   ├── chatbot-service/        # AI RAG (pgvector + Groq)
│   ├── docker/                 # Script khởi tạo Postgres/pgvector/MongoDB
│   ├── data-seed/              # Dữ liệu mẫu & script nạp seed (ps1/sh)
│   ├── secrets/                # Nơi đặt firebase-config.json & gcp-service-account.json
│   ├── .env.example            # Mẫu biến môi trường backend
│   └── docker-compose.yml      # Điều phối toàn bộ 13 container
├── smartship-admin/            # React + Vite Admin Dashboard
│   ├── src/                    # Pages, Context Auth, ProtectedRoute, Axios API
│   └── .env.example            # Mẫu biến môi trường Admin Web
├── flutter/myapp_new/          # Ứng dụng di động Flutter (Sender & Driver)
│   ├── lib/                    # Core HTTP client, Firebase bridge, Features UI
│   └── test/                   # Unit & Widget tests
├── screenshot/                 # Ảnh chụp giao diện hệ thống
├── firestore.rules             # Firestore Security Rules cho tính năng Chat
├── firebase.json               # Cấu hình deploy Firestore Rules
└── .firebaserc                 # Liên kết Firebase project
```

---

## Hướng dẫn cài đặt & khởi chạy

### Yêu cầu môi trường
- **Docker & Docker Compose** (khuyên dùng để chạy toàn bộ Backend + 5 dịch vụ hạ tầng)
- **Java 17+** (nếu chạy Maven test hoặc chạy service ngoài Docker)
- **Node.js 20+ & npm** (cho Admin Web)
- **Flutter SDK (Dart 3.11+)** (cho ứng dụng di động)

---

### 1. Khởi chạy Backend (Docker Compose)

> **Hướng dẫn cài đặt chi tiết cho Backend** (cấu hình từng biến môi trường, chạy bằng Docker hoặc chạy thủ công từng microservice qua IDE/Maven, xử lý sự cố): xem tại **[SmartShip_backend/README.md](SmartShip_backend/README.md)**.
> - Lấy file khóa Firebase & Google Cloud Storage: **[SmartShip_backend/secrets/README.md](SmartShip_backend/secrets/README.md)**
> - Nạp dữ liệu mẫu & tài khoản demo: **[SmartShip_backend/data-seed/README.md](SmartShip_backend/data-seed/README.md)**

Khởi chạy nhanh bằng Docker Compose:

```powershell
cd SmartShip_backend

# 1. Tạo file .env từ file mẫu và điền các khóa thực tế (MAPBOX_ACCESS_TOKEN, GROQ_API_KEY, VNPAY_*, JWT_SECRET...)
Copy-Item .env.example .env

# 2. Đặt 2 file Service Account vào thư mục SmartShip_backend/secrets/ (xem SmartShip_backend/secrets/README.md):
#    - secrets/firebase-config.json
#    - secrets/gcp-service-account.json

# 3. Build và khởi chạy toàn bộ hạ tầng + 8 microservices
docker compose up -d --build
```

Sau khi các container ở trạng thái `Healthy` / `Running`:
- **API Gateway:** `http://localhost:8080`
- **Swagger UI tập trung:** `http://localhost:8080/swagger-ui.html`
- **Nạp dữ liệu mẫu (tùy chọn):**
  ```powershell
  # Windows PowerShell
  .\data-seed\run-seed.ps1
  ```
  ```bash
  # macOS / Linux
  bash ./data-seed/run-seed.sh
  ```

---

### 2. Triển khai Firestore Security Rules (cho tính năng Chat)

Đảm bảo đã bật **Firebase Authentication** trên Firebase Console, sau đó deploy [firestore.rules](firestore.rules) từ thư mục gốc `SmartShip_v2`:

```powershell
npx -y firebase-tools@latest login
npx -y firebase-tools@latest deploy --only firestore:rules --dry-run
npx -y firebase-tools@latest deploy --only firestore:rules
```

---

### 3. Khởi chạy Admin Web (`smartship-admin`)

```powershell
cd smartship-admin

# Tạo file cấu hình môi trường cục bộ và điền VITE_MAPBOX_TOKEN
Copy-Item .env.example .env.local

npm install
npm run dev
```

Mở trình duyệt tại `http://localhost:5173`.

---

### 4. Khởi chạy ứng dụng di động Flutter (`flutter/myapp_new`)

```powershell
cd flutter\myapp_new
flutter pub get

# Android Emulator (trỏ về host qua 10.0.2.2)
flutter run `
  --dart-define=API_BASE_URL=http://10.0.2.2:8080 `
  --dart-define=MAPBOX_TOKEN=<YOUR_MAPBOX_TOKEN>

# Thiết bị thật / iOS Simulator / Web (thay IP LAN máy chạy Backend nếu dùng thiết bị thật)
flutter run `
  --dart-define=API_BASE_URL=http://localhost:8080 `
  --dart-define=MAPBOX_TOKEN=<YOUR_MAPBOX_TOKEN>
```

---

## Tài khoản demo (Seed Data)

> Nếu bạn chạy script `data-seed/run-seed.ps1` (hoặc `run-seed.sh`), các tài khoản sau có chung mật khẩu **`SmartShip@123`**:

| Vai trò | Số điện thoại | Trạng thái | Ghi chú |
|---|---|---|---|
| `ADMIN` | `0901000001` | `ACTIVE` | Đăng nhập trên Admin Web (`http://localhost:5173`) |
| `SENDER` | `0902000001` | `ACTIVE` | Khách hàng VIP (hạng `DIAMOND`) |
| `SENDER` | `0902000002` | `ACTIVE` | Khách hàng thường |
| `DRIVER` | `0903000001` | `ACTIVE` | Tài xế đã duyệt, nhận đơn được ngay |
| `DRIVER` | `0903000002` | `PENDING` | Tài xế đang chờ Admin duyệt / từ chối KYC |
| `DRIVER` | `0903000003` | `LOCKED` | Tài khoản bị khóa (test mở khóa) |

*(Ngoài ra, `auth-service` còn tự khởi tạo tài khoản Admin mặc định theo biến `ADMIN_PHONE` / `ADMIN_INITIAL_PASSWORD` trong `.env`, mặc định `0900000000` / `Admin@123456`.)*

---

## Kiểm thử (Testing)

### Backend (JUnit 5 + Mockito)
```powershell
cd SmartShip_backend\api-gateway  ; .\mvnw.cmd test
cd SmartShip_backend\auth-service ; .\mvnw.cmd test
cd SmartShip_backend\user-service ; .\mvnw.cmd test
```

### Admin Web (ESLint + Vitest + React Testing Library + MSW + Production Build)
```powershell
cd smartship-admin
npm run lint
npm test
npm run build
```

### Flutter Mobile (Unit + Contract + Widget Tests + Static Analysis)
```powershell
cd flutter\myapp_new
flutter test
flutter analyze --no-fatal-infos
```
