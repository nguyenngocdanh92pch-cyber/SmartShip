-- ==============================================================================
-- 02. User Service Seed (Database: user_profiles_db)
-- ==============================================================================

INSERT INTO tier_configs (tier_name, min_points)
VALUES
    ('BRONZE',   0),
    ('SILVER',   2500),
    ('GOLD',     5000),
    ('PLATINUM', 10000),
    ('DIAMOND',  20000)
ON CONFLICT (tier_name) DO NOTHING;

INSERT INTO user_profiles (
    user_id, full_name, phone, role, avatar_url, default_address,
    id_card_image_url, driver_license_url, id_card_back_url, vehicle_reg_url,
    vehicle_info, reward_points, total_orders, tier, status, version
)
VALUES
    (101, 'Admin Demo SmartShip', '0901000001', 'ADMIN',
     NULL, 'Trụ sở SmartShip, Quận 1, TP.HCM',
     NULL, NULL, NULL, NULL,
     NULL, 0, 0, 'BRONZE', 'ACTIVE', 0),

    (102, 'Nguyễn Minh Anh (VIP)', '0902000001', 'SENDER',
     'https://storage.googleapis.com/smartship-danh/users/demo-sender-vip.png',
     '72 Lê Thánh Tôn, Phường Bến Nghé, Quận 1, TP.HCM',
     NULL, NULL, NULL, NULL,
     NULL, 25000, 42, 'DIAMOND', 'ACTIVE', 0),

    (103, 'Trần Quốc Bảo', '0902000002', 'SENDER',
     'https://storage.googleapis.com/smartship-danh/users/demo-sender-2.png',
     '227 Nguyễn Văn Cừ, Phường 4, Quận 5, TP.HCM',
     NULL, NULL, NULL, NULL,
     NULL, 3200, 8, 'SILVER', 'ACTIVE', 0),

    (104, 'Lê Hoàng Nam (Tài xế)', '0903000001', 'DRIVER',
     'https://storage.googleapis.com/smartship-danh/users/demo-driver-1.png',
     '180 Cao Lỗ, Phường 4, Quận 8, TP.HCM',
     'https://storage.googleapis.com/smartship-danh/users/demo-cccd-front-104.jpg',
     'https://storage.googleapis.com/smartship-danh/users/demo-license-104.jpg',
     'https://storage.googleapis.com/smartship-danh/users/demo-cccd-back-104.jpg',
     'https://storage.googleapis.com/smartship-danh/users/demo-reg-104.jpg',
     '{"vehicleType":"MOTORBIKE","brand":"Honda","model":"Wave Alpha","color":"Xanh","licensePlate":"59D1-88990"}'::jsonb,
     1850, 35, 'BRONZE', 'ACTIVE', 0),

    (105, 'Phạm Văn Hùng (Chờ duyệt)', '0903000002', 'DRIVER',
     NULL, '45 Phan Đăng Lưu, Quận Phú Nhuận, TP.HCM',
     'https://storage.googleapis.com/smartship-danh/users/demo-cccd-front-105.jpg',
     'https://storage.googleapis.com/smartship-danh/users/demo-license-105.jpg',
     NULL, NULL,
     '{"vehicleType":"VAN","brand":"Suzuki","model":"Carry Pro","color":"Trắng","licensePlate":"51C-45678"}'::jsonb,
     0, 0, 'BRONZE', 'PENDING', 0),

    (106, 'Đỗ Thanh Tùng (Bị khóa)', '0903000003', 'DRIVER',
     NULL, '12 Võ Văn Ngân, TP. Thủ Đức, TP.HCM',
     'https://storage.googleapis.com/smartship-danh/users/demo-cccd-front-106.jpg',
     'https://storage.googleapis.com/smartship-danh/users/demo-license-106.jpg',
     NULL, NULL,
     '{"vehicleType":"MOTORBIKE","brand":"Yamaha","model":"Sirius","color":"Đen","licensePlate":"59X2-11223"}'::jsonb,
     120, 4, 'BRONZE', 'LOCKED', 0)
ON CONFLICT (user_id) DO NOTHING;
