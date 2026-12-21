import 'api_config.dart';

class AppConstants {
  static const String baseUrl = ApiConfig.baseUrl;

  // Trạng thái đơn hàng (Đồng bộ 100% với Backend ShipmentStatus enum)
  static const String statusWaitingPayment = 'WAITING_PAYMENT';
  static const String statusPending = 'PENDING';
  static const String statusAccepted = 'ACCEPTED';
  static const String statusPickedUp = 'PICKED_UP';
  static const String statusAtWarehouse = 'AT_WAREHOUSE';
  static const String statusDelivering = 'DELIVERING';
  static const String statusDelivered = 'DELIVERED';
  static const String statusCancelled = 'CANCELLED';

  // VehicleType enum
  static const String vehicleMotorbike = 'MOTORBIKE';
  static const String vehicleBike = 'BIKE';
  static const String vehicleCar = 'CAR';
  static const String vehicleVan = 'VAN';
  static const String vehicleTruck = 'TRUCK';

  // FCM Topics (Đồng bộ với PromotionSendRequest backend)
  static const String topicAllSenders = 'ALL_SENDERS';
  static const String topicAllDrivers = 'ALL_DRIVERS';
  static const String topicDiamondSenders = 'DIAMOND_SENDERS';
}
