# SmartShip Backend — Docker Compose Guide

## 1. Chuẩn bị trước khi chạy
1. Tạo file `.env` ở thư mục gốc `SmartShip_backend/` từ mẫu `.env.example`:
   ```bash
   cp .env.example .env
   ```
   Điền các giá trị bí mật thật (`POSTGRES_PASSWORD`, `JWT_SECRET`, `GATEWAY_SHARED_SECRET`, `INTERNAL_SERVICE_SECRET`, `GROQ_API_KEY`, `MAPBOX_ACCESS_TOKEN`, `VNPAY_TMN_CODE`, `VNPAY_HASH_SECRET`, `ADMIN_PHONE`, `ADMIN_INITIAL_PASSWORD`).
2. Đặt các file credentials (không commit lên Git) vào thư mục `secrets/`:
   - `secrets/firebase-config.json`
   - `secrets/gcp-service-account.json`

## 2. Khởi chạy toàn bộ hệ thống (Production-like)
```bash
docker compose up -d --build
```
Chỉ duy nhất cổng `8080` của `api-gateway` được mở ra ngoài. Toàn bộ 7 microservices và các database/broker giao tiếp trong mạng nội bộ `smartship-net`.

## 3. Chạy chế độ Development (mở thêm cổng DB, Redis, RabbitMQ UI)
```bash
docker compose -f docker-compose.yml -f docker/docker-compose.dev.yml up -d --build
```
- API Gateway: `http://localhost:8080`
- RabbitMQ Management UI: `http://localhost:15672`
- PostgreSQL Core (DBeaver / pgAdmin): `127.0.0.1:5434` (user `smartship`)
- PostgreSQL Vector (DBeaver / pgAdmin): `127.0.0.1:5435` (user `smartship_vector`, db `chatbot_db`)
## 4. Nạp dữ liệu mẫu (Data Seed) để test nhanh
Sau khi các container đã lên xong, chạy 1 lệnh để nạp sẵn tài khoản các role (`ADMIN`, `SENDER`, `DRIVER`), đơn hàng, voucher, ví tài xế, GPS và tri thức Chatbot:
- Windows PowerShell: `.\data-seed\run-seed.ps1`
- Linux / macOS: `./data-seed/run-seed.sh`
Xem chi tiết danh sách tài khoản demo tại `data-seed/README.md` và mở Swagger UI tại `http://localhost:8080/swagger-ui.html`.

## 5. Kiểm tra trạng thái & Dừng hệ thống
```bash
docker compose ps
docker compose logs -f api-gateway auth-service
docker compose down
```
