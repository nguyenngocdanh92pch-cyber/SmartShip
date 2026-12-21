-- ==============================================================================
-- 01. Auth Service Seed (Database: user_db)
-- All demo accounts share the same BCrypt (cost 12) password: SmartShip@123
-- ==============================================================================

INSERT INTO users (id, phone_number, password_hash, full_name, role, account_status, created_at)
VALUES
    (101, '0901000001', '$2a$12$qdQyvV3a0IedA5EzUBUs9OAMPtnzb/4pmXhWun/IZn9I2GseBFCx.', 'Admin Demo SmartShip',   'ADMIN',  'ACTIVE',  NOW() - INTERVAL '30 days'),
    (102, '0902000001', '$2a$12$qdQyvV3a0IedA5EzUBUs9OAMPtnzb/4pmXhWun/IZn9I2GseBFCx.', 'Nguyễn Minh Anh (VIP)',  'SENDER', 'ACTIVE',  NOW() - INTERVAL '25 days'),
    (103, '0902000002', '$2a$12$qdQyvV3a0IedA5EzUBUs9OAMPtnzb/4pmXhWun/IZn9I2GseBFCx.', 'Trần Quốc Bảo',          'SENDER', 'ACTIVE',  NOW() - INTERVAL '15 days'),
    (104, '0903000001', '$2a$12$qdQyvV3a0IedA5EzUBUs9OAMPtnzb/4pmXhWun/IZn9I2GseBFCx.', 'Lê Hoàng Nam (Tài xế)',  'DRIVER', 'ACTIVE',  NOW() - INTERVAL '20 days'),
    (105, '0903000002', '$2a$12$qdQyvV3a0IedA5EzUBUs9OAMPtnzb/4pmXhWun/IZn9I2GseBFCx.', 'Phạm Văn Hùng (Chờ duyệt)', 'DRIVER', 'PENDING', NOW() - INTERVAL '2 days'),
    (106, '0903000003', '$2a$12$qdQyvV3a0IedA5EzUBUs9OAMPtnzb/4pmXhWun/IZn9I2GseBFCx.', 'Đỗ Thanh Tùng (Bị khóa)',   'DRIVER', 'LOCKED',  NOW() - INTERVAL '10 days')
ON CONFLICT (phone_number) DO NOTHING;

SELECT setval(pg_get_serial_sequence('users', 'id'), COALESCE((SELECT MAX(id) FROM users), 1));
