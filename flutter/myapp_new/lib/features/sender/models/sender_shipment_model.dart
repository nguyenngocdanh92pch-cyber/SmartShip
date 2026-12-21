import 'package:flutter/material.dart';

enum SenderShipmentStatus {
  waitingPayment,
  pending,
  accepted,
  pickedUp,
  atWarehouse,
  delivering,
  delivered,
  cancelled,
}

class SenderShipmentModel {
  final String id;
  final String driverId;
  final String driverName;
  final String pickupAddress;
  final String dropoffAddress;
  final String packageDescription;
  final double shippingFee;
  final SenderShipmentStatus status;
  final String createdAt;
  final int? totalOrders;

  SenderShipmentModel({
    required this.id,
    required this.driverId,
    required this.driverName,
    required this.pickupAddress,
    required this.dropoffAddress,
    required this.packageDescription,
    required this.shippingFee,
    this.status = SenderShipmentStatus.pending,
    required this.createdAt,
    this.totalOrders,
  });

  factory SenderShipmentModel.fromJson(Map<String, dynamic> json) {
    return SenderShipmentModel(
      id: json['id']?.toString() ?? '',
      driverId:
          json['driverId']?.toString() ?? json['driver_id']?.toString() ?? '',
      driverName: json['driverName'] ?? json['driver_name'] ?? 'Tài xế',
      pickupAddress: json['pickupAddress'] ?? 'Chưa xác định',
      // Backend `ShipmentResponseDTO` returns `deliveryAddress`
      dropoffAddress:
          json['deliveryAddress'] ??
          json['destinationAddress'] ??
          json['dropoffAddress'] ??
          'Chưa xác định',
      packageDescription: json['packageDescription'] ?? '',
      shippingFee:
          double.tryParse(
            json['shippingCost']?.toString() ??
                json['shippingFee']?.toString() ??
                '0',
          ) ??
          0.0,
      status: _parseStatus(json['status']?.toString()),
      createdAt: json['createdAt']?.toString() ?? '',
      totalOrders: (json['totalOrders'] as num?)?.toInt() ?? 0,
    );
  }

  static SenderShipmentStatus _parseStatus(String? status) {
    switch (status?.toUpperCase()) {
      case 'WAITING_PAYMENT':
        return SenderShipmentStatus.waitingPayment;
      case 'PENDING':
        return SenderShipmentStatus.pending;
      case 'ACCEPTED':
        return SenderShipmentStatus.accepted;
      case 'PICKED_UP':
        return SenderShipmentStatus.pickedUp;
      case 'AT_WAREHOUSE':
        return SenderShipmentStatus.atWarehouse;
      case 'DELIVERING':
      case 'IN_TRANSIT':
        return SenderShipmentStatus.delivering;
      case 'DELIVERED':
        return SenderShipmentStatus.delivered;
      case 'CANCELLED':
        return SenderShipmentStatus.cancelled;
      default:
        return SenderShipmentStatus.pending;
    }
  }

  String get statusText {
    switch (status) {
      case SenderShipmentStatus.waitingPayment:
        return 'Chờ thanh toán';
      case SenderShipmentStatus.pending:
        return 'Đang tìm tài xế';
      case SenderShipmentStatus.accepted:
        return 'Đã nhận đơn';
      case SenderShipmentStatus.pickedUp:
        return 'Đã lấy hàng';
      case SenderShipmentStatus.atWarehouse:
        return 'Tại kho';
      case SenderShipmentStatus.delivering:
        return 'Đang giao hàng';
      case SenderShipmentStatus.delivered:
        return 'Hoàn thành';
      case SenderShipmentStatus.cancelled:
        return 'Đã hủy';
    }
  }

  Color get statusColor {
    switch (status) {
      case SenderShipmentStatus.waitingPayment:
        return Colors.redAccent;
      case SenderShipmentStatus.pending:
        return Colors.orange;
      case SenderShipmentStatus.accepted:
        return Colors.blue;
      case SenderShipmentStatus.pickedUp:
        return Colors.indigo;
      case SenderShipmentStatus.atWarehouse:
        return Colors.deepPurple;
      case SenderShipmentStatus.delivering:
        return Colors.teal;
      case SenderShipmentStatus.delivered:
        return Colors.green;
      case SenderShipmentStatus.cancelled:
        return Colors.red;
    }
  }
}
