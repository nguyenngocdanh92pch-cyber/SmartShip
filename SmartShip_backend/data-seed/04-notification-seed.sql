-- ==============================================================================
-- 04. Notification Service Seed (Database: notification_service_db)
-- ==============================================================================

INSERT INTO notification_logs (id, user_id, is_read, target_token, title, body, sent_at)
VALUES
    (101, 102, false, 'TOPIC:USER_102', 'Đơn hàng #105 đã giao thành công', 'Cảm ơn bạn đã sử dụng SmartShip! Hãy đánh giá tài xế nhé.', NOW() - INTERVAL '22 hours'),
    (102, 102, true,  'TOPIC:DIAMOND_SENDERS', 'Ưu đãi độc quyền hạng Kim Cương', 'Nhập mã SMARTSHIP30 giảm ngay 30.000đ cho đơn kế tiếp.', NOW() - INTERVAL '3 days'),
    (103, 103, false, 'TOPIC:USER_103', 'Tài xế đã nhận đơn #103', 'Tài xế Lê Hoàng Nam đang trên đường tới điểm lấy hàng.', NOW() - INTERVAL '30 minutes'),
    (104, 104, false, 'TOPIC:ALL_DRIVERS', 'Có đơn hàng mới #102!', 'Khách hàng vừa thanh toán đơn #102 tại Quận 5. Nhận đơn ngay!', NOW() - INTERVAL '18 minutes')
ON CONFLICT (id) DO NOTHING;

SELECT setval(pg_get_serial_sequence('notification_logs', 'id'), COALESCE((SELECT MAX(id) FROM notification_logs), 1));

INSERT INTO campaign_history (id, title, body, target_audience, status, created_at)
VALUES
    (101, 'Chào mừng thành viên mới SmartShip', 'Nhập mã WELCOME15K giảm 15.000đ cho mọi đơn nội thành.', 'ALL_SENDERS', 'SENT', NOW() - INTERVAL '5 days'),
    (102, 'Ưu đãi độc quyền hạng Kim Cương', 'Nhập mã SMARTSHIP30 giảm ngay 30.000đ cho đơn kế tiếp.', 'DIAMOND_SENDERS', 'SENT', NOW() - INTERVAL '3 days')
ON CONFLICT (id) DO NOTHING;

SELECT setval(pg_get_serial_sequence('campaign_history', 'id'), COALESCE((SELECT MAX(id) FROM campaign_history), 1));
