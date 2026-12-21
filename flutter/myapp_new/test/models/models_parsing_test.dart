import 'package:flutter_test/flutter_test.dart';
import 'package:myapp_new/features/driver/earnings/models/earnings_summary.dart';
import 'package:myapp_new/features/driver/home/models/shipment_model.dart';
import 'package:myapp_new/features/driver/profile/models/user_profile.dart';
import 'package:myapp_new/features/sender/models/sender_shipment_model.dart';

void main() {
  group('Model JSON parsing aligned with Spring Boot DTOs', () {
    test('UserProfile parses totalOrders and emits whitelisted UpdateProfileRequest', () {
      final profile = UserProfile.fromJson({
        'userId': 102,
        'fullName': 'Nguyen Van A',
        'phone': '0902000001',
        'avatarUrl': 'https://storage.googleapis.com/bucket/a.jpg',
        'defaultAddress': 'Q1, TP.HCM',
        'vehicleInfo': '{"make":"Honda","plate":"59C-123.45"}',
        'rewardPoints': 5000,
        'totalOrders': 18,
        'tier': 'GOLD',
        'status': 'ACTIVE',
      });

      expect(profile.totalOrders, 18);
      expect(profile.tier, 'GOLD');

      final payload = profile.toUpdateRequestJson();
      expect(payload.containsKey('userId'), isFalse);
      expect(payload.containsKey('rewardPoints'), isFalse);
      expect(payload['fullName'], 'Nguyen Van A');
      expect(payload['avatarUrl'], 'https://storage.googleapis.com/bucket/a.jpg');

      // Non-https URL should not be sent to @URL(protocol="https")
      profile.avatarUrl = '{"url":"not-https"}';
      expect(profile.toUpdateRequestJson().containsKey('avatarUrl'), isFalse);
    });

    test('SenderShipmentModel parses deliveryAddress and all 8 ShipmentStatus values', () {
      final model = SenderShipmentModel.fromJson({
        'id': 107,
        'driverId': 204,
        'driverName': 'Driver B',
        'pickupAddress': '123 Le Loi, Q1',
        'deliveryAddress': '456 Nguyen Hue, Q1',
        'packageDescription': 'Tai lieu',
        'shippingCost': 53400,
        'status': 'WAITING_PAYMENT',
        'createdAt': '2026-12-21T06:00:00',
      });

      expect(model.dropoffAddress, '456 Nguyen Hue, Q1');
      expect(model.status, SenderShipmentStatus.waitingPayment);
      expect(model.statusText, 'Chờ thanh toán');

      final statuses = {
        'WAITING_PAYMENT': SenderShipmentStatus.waitingPayment,
        'PENDING': SenderShipmentStatus.pending,
        'ACCEPTED': SenderShipmentStatus.accepted,
        'PICKED_UP': SenderShipmentStatus.pickedUp,
        'AT_WAREHOUSE': SenderShipmentStatus.atWarehouse,
        'DELIVERING': SenderShipmentStatus.delivering,
        'DELIVERED': SenderShipmentStatus.delivered,
        'CANCELLED': SenderShipmentStatus.cancelled,
      };
      for (final entry in statuses.entries) {
        final s = SenderShipmentModel.fromJson({'status': entry.key});
        expect(s.status, entry.value);
      }
    });

    test('ShipmentModel and EarningsSummary parse backend DTOs cleanly', () {
      final shipment = ShipmentModel.fromJson({
        'id': 10,
        'senderId': 102,
        'senderName': 'Nguyen Van A',
        'driverName': 'Tài xế',
        'pickupAddress': 'Q1',
        'pickupLongitude': 106.7,
        'pickupLatitude': 10.77,
        'packageDescription': 'Box',
        'packageValue': 500000,
        'shippingCost': 35000,
        'status': 'PENDING',
        'imageUrls': ['https://storage.googleapis.com/img1.jpg'],
      });
      expect(shipment.id, 10);
      expect(shipment.imageUrls.length, 1);

      final summary = EarningsSummary.fromJson({
        'totalEarnings': 250000,
        'totalDeliveries': 6,
        'tipsEarned': 15000,
        'hoursOnline': '4h 30m',
        'chartData': [
          {'label': '10h', 'value': 100000},
        ],
      });
      expect(summary.totalEarnings, 250000);
      expect(summary.chartData.first.label, '10h');
    });
  });
}
