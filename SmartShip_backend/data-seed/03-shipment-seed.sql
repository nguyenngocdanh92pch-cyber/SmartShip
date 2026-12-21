-- ==============================================================================
-- 03. Shipment Service Seed (Database: shipment_service_db + PostGIS)
-- ==============================================================================

-- 1. System Settings (pricing rules used by routing-service)
INSERT INTO system_settings (setting_key, setting_value)
VALUES
    ('base_fare',           '18000'),
    ('min_fare',            '20000'),
    ('price_per_km',        '12000'),
    ('peak_hour_surcharge', '15'),
    ('holiday_surcharge',   '20'),
    ('vehicle_motorbike',   '1.0'),
    ('vehicle_bike',        '1.0'),
    ('vehicle_car',         '1.4'),
    ('vehicle_van',         '1.6'),
    ('vehicle_truck',       '2.0')
ON CONFLICT (setting_key) DO NOTHING;

-- 2. Vouchers (active, VIP, expired, and exhausted for testing all validation cases)
INSERT INTO vouchers (id, code, discount_amount, usage_limit, used_count, valid_until, is_active)
VALUES
    (101, 'WELCOME15K', 15000.00, 100, 12, NOW() + INTERVAL '90 days', true),
    (102, 'SMARTSHIP30', 30000.00, 50,  5,  NOW() + INTERVAL '60 days', true),
    (103, 'EXPIRED2025', 20000.00, 50,  10, NOW() - INTERVAL '30 days', true),
    (104, 'SOLDOUT10K',  10000.00, 5,   5,  NOW() + INTERVAL '30 days', true)
ON CONFLICT (code) DO NOTHING;

SELECT setval(pg_get_serial_sequence('vouchers', 'id'), COALESCE((SELECT MAX(id) FROM vouchers), 1));

-- 3. Shipments across all lifecycle states (HCMC coordinates)
INSERT INTO shipments (
    id, sender_id, driver_id,
    pickup_address, pickup_location,
    delivery_address, delivery_location,
    package_description, package_value, shipping_cost,
    status, created_at, republished_at,
    vehicle_type, driver_license_plate, driver_vehicle_brand, driver_vehicle_model, driver_vehicle_color,
    accepted_at, picked_up_at, updated_at,
    rating, applied_voucher_code, paid_at, transaction_no, version
)
VALUES
    -- 101: WAITING_PAYMENT (ready to test POST /shipments/payments/create-url)
    (101, 102, NULL,
     '72 Lê Thánh Tôn, Quận 1, TP.HCM', ST_SetSRID(ST_MakePoint(106.7019, 10.7779), 4326),
     '135 Nam Kỳ Khởi Nghĩa, Quận 1, TP.HCM', ST_SetSRID(ST_MakePoint(106.6953, 10.7769), 4326),
     'Hồ sơ hợp đồng niêm phong', 500000.00, 25000.00,
     'WAITING_PAYMENT', NOW() - INTERVAL '15 minutes', NULL,
     'MOTORBIKE', NULL, NULL, NULL, NULL,
     NULL, NULL, NOW() - INTERVAL '15 minutes',
     NULL, NULL, NULL, NULL, 0),

    -- 102: PENDING (available for DRIVER 104 to test POST /shipments/102/accept)
    (102, 102, NULL,
     '227 Nguyễn Văn Cừ, Quận 5, TP.HCM', ST_SetSRID(ST_MakePoint(106.6822, 10.7629), 4326),
     '208 Nguyễn Hữu Cảnh, Bình Thạnh, TP.HCM', ST_SetSRID(ST_MakePoint(106.7218, 10.7950), 4326),
     'Hộp linh kiện điện tử dễ vỡ', 3500000.00, 48000.00,
     'PENDING', NOW() - INTERVAL '20 minutes', NULL,
     'MOTORBIKE', NULL, NULL, NULL, NULL,
     NULL, NULL, NOW() - INTERVAL '18 minutes',
     NULL, 'WELCOME15K', NOW() - INTERVAL '18 minutes', 'VNP20261219001', 0),

    -- 103: ACCEPTED by DRIVER 104 (test arrived-pickup & status -> PICKED_UP)
    (103, 103, 104,
     '268 Lý Thường Kiệt, Quận 10, TP.HCM', ST_SetSRID(ST_MakePoint(106.6579, 10.7721), 4326),
     '123 Cộng Hòa, Tân Bình, TP.HCM', ST_SetSRID(ST_MakePoint(106.6518, 10.8012), 4326),
     'Quần áo thời trang (2kg)', 850000.00, 36000.00,
     'ACCEPTED', NOW() - INTERVAL '45 minutes', NULL,
     'MOTORBIKE', '59D1-88990', 'Honda', 'Wave Alpha', 'Xanh',
     NOW() - INTERVAL '30 minutes', NULL, NOW() - INTERVAL '30 minutes',
     NULL, NULL, NOW() - INTERVAL '40 minutes', 'VNP20261219002', 0),

    -- 104: PICKED_UP by DRIVER 104 (test status -> AT_WAREHOUSE to earn wallet reward)
    (104, 102, 104,
     '1 Công Xã Paris, Quận 1, TP.HCM', ST_SetSRID(ST_MakePoint(106.6990, 10.7798), 4326),
     '10 Mai Chí Thọ, TP. Thủ Đức, TP.HCM', ST_SetSRID(ST_MakePoint(106.7263, 10.7782), 4326),
     'Hộp bánh trung thu cao cấp', 1200000.00, 54000.00,
     'PICKED_UP', NOW() - INTERVAL '2 hours', NULL,
     'MOTORBIKE', '59D1-88990', 'Honda', 'Wave Alpha', 'Xanh',
     NOW() - INTERVAL '1 hour 45 minutes', NOW() - INTERVAL '1 hour 20 minutes', NOW() - INTERVAL '1 hour 20 minutes',
     NULL, NULL, NOW() - INTERVAL '1 hour 55 minutes', 'VNP20261219003', 0),

    -- 105: DELIVERED (unrated — SENDER 102 can test POST /shipments/105/rate?rating=5)
    (105, 102, 104,
     '65 Lê Lợi, Quận 1, TP.HCM', ST_SetSRID(ST_MakePoint(106.7010, 10.7734), 4326),
     '458 Minh Khai, Quận 3, TP.HCM', ST_SetSRID(ST_MakePoint(106.6881, 10.7765), 4326),
     'Sách giáo khoa & văn phòng phẩm', 420000.00, 32000.00,
     'DELIVERED', NOW() - INTERVAL '1 day', NULL,
     'MOTORBIKE', '59D1-88990', 'Honda', 'Wave Alpha', 'Xanh',
     NOW() - INTERVAL '23 hours 40 minutes', NOW() - INTERVAL '23 hours 20 minutes', NOW() - INTERVAL '22 hours 50 minutes',
     NULL, 'WELCOME15K', NOW() - INTERVAL '23 hours 55 minutes', 'VNP20261218001', 0),

    -- 106: DELIVERED & RATED 5 stars (contributes to analytics & earnings)
    (106, 103, 104,
     '30 Bờ Bao Tân Thắng, Tân Phú, TP.HCM', ST_SetSRID(ST_MakePoint(106.6177, 10.8017), 4326),
     '18 Hoàng Văn Thụ, Phú Nhuận, TP.HCM', ST_SetSRID(ST_MakePoint(106.6780, 10.7995), 4326),
     'Thiết bị gia dụng nhỏ', 2100000.00, 68000.00,
     'DELIVERED', NOW() - INTERVAL '2 days', NULL,
     'VAN', '59D1-88990', 'Honda', 'Wave Alpha', 'Xanh',
     NOW() - INTERVAL '47 hours 30 minutes', NOW() - INTERVAL '47 hours', NOW() - INTERVAL '46 hours',
     5, 'SMARTSHIP30', NOW() - INTERVAL '47 hours 50 minutes', 'VNP20261217001', 0)
ON CONFLICT (id) DO NOTHING;

SELECT setval(pg_get_serial_sequence('shipments', 'id'), COALESCE((SELECT MAX(id) FROM shipments), 1));

-- 4. Package Images
INSERT INTO package_images (id, image_url, shipment_id)
VALUES
    (101, 'https://storage.googleapis.com/smartship-danh/packages/demo-pkg-102.jpg', 102),
    (102, 'https://storage.googleapis.com/smartship-danh/packages/demo-pkg-104.jpg', 104),
    (103, 'https://storage.googleapis.com/smartship-danh/packages/demo-pkg-105.jpg', 105)
ON CONFLICT (id) DO NOTHING;

SELECT setval(pg_get_serial_sequence('package_images', 'id'), COALESCE((SELECT MAX(id) FROM package_images), 1));

-- 5. Driver Wallet & Transactions (DRIVER 104 has 250,000 VND ready to test withdraw)
INSERT INTO driver_wallet (driver_id, balance, last_updated, version)
VALUES
    (104, 250000.00, NOW() - INTERVAL '2 hours', 0)
ON CONFLICT (driver_id) DO NOTHING;

INSERT INTO wallet_transaction (id, driver_id, shipment_id, tx_type, amount, description, created_at)
VALUES
    (101, 104, 105, 'TASK_REWARD',  4000.00,   'Thưởng lấy hàng về kho đơn #105', NOW() - INTERVAL '1 day'),
    (102, 104, 106, 'TASK_REWARD',  4500.00,   'Thưởng lấy hàng về kho đơn #106 (Thưởng năng suất 500đ)', NOW() - INTERVAL '2 days'),
    (103, 104, NULL, 'WITHDRAWAL', -50000.00,  'Rút tiền về ngân hàng: Vietcombank - 0071001234567', NOW() - INTERVAL '12 hours')
ON CONFLICT (id) DO NOTHING;

SELECT setval(pg_get_serial_sequence('wallet_transaction', 'id'), COALESCE((SELECT MAX(id) FROM wallet_transaction), 1));
