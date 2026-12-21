import 'dart:convert';
import 'dart:io';
import 'package:flutter/foundation.dart';
import 'package:http/http.dart' as http;
import '../../features/driver/profile/models/user_profile.dart';
import '../utils/session_manager.dart';
import 'auth_http_client.dart';
import 'firebase_auth_bridge.dart';

class ApiService {
  static AuthHttpClient get _client => AuthHttpClient.instance;

  /// Calls `POST /auth/logout` with current Bearer token and refreshToken,
  /// then clears local session.
  static Future<void> logout() async {
    try {
      final token = await SessionManager.getToken();
      final refreshToken = await SessionManager.getRefreshToken();
      if (token != null && token.isNotEmpty) {
        await _client.post(
          '/auth/logout',
          body: refreshToken != null ? {'refreshToken': refreshToken} : {},
        );
      }
    } catch (e) {
      debugPrint('Logout API warning: $e');
    } finally {
      await FirebaseAuthBridge.signOut();
      await SessionManager.logout();
    }
  }

  /// `POST /auth/firebase-token` — exchanges SmartShip JWT for a Firebase
  /// Custom Token (`uid = userId`) used to authenticate Firestore Chat.
  static Future<String?> fetchFirebaseCustomToken() async {
    try {
      final response = await _client.post('/auth/firebase-token');
      if (response.statusCode == 200) {
        final decoded = jsonDecode(utf8.decode(response.bodyBytes));
        if (decoded is Map<String, dynamic> && decoded['customToken'] != null) {
          return decoded['customToken'].toString();
        }
      }
    } catch (e) {
      debugPrint('Error fetching Firebase custom token: $e');
    }
    return null;
  }

  /// `GET /users/me` — identifies user from JWT principal (no query userId).
  static Future<UserProfile?> getProfile([int? ignoredUserId]) async {
    try {
      final response = await _client.get('/users/me');
      if (response.statusCode == 200) {
        return UserProfile.fromJson(
          jsonDecode(utf8.decode(response.bodyBytes)),
        );
      }
    } catch (e) {
      debugPrint('Error fetching profile: $e');
    }
    return null;
  }

  /// `POST /users/upload-image` — returns extracted `url` field from JSON `{"url":"https://..."}`.
  static Future<String?> uploadImage(File file) async {
    try {
      final multipartFile = await http.MultipartFile.fromPath(
        'file',
        file.path,
      );
      final response = await _client.sendMultipart(
        'POST',
        '/users/upload-image',
        files: [multipartFile],
      );
      if (response.statusCode == 200 || response.statusCode == 201) {
        final decoded = jsonDecode(utf8.decode(response.bodyBytes));
        if (decoded is Map<String, dynamic> && decoded['url'] != null) {
          return decoded['url'].toString();
        }
      }
    } catch (e) {
      debugPrint('Error uploading image: $e');
    }
    return null;
  }

  /// `PUT /users/me` — sends only fields accepted by backend `UpdateProfileRequest`.
  static Future<bool> updateProfile(UserProfile profile) async {
    try {
      final response = await _client.put(
        '/users/me',
        body: profile.toUpdateRequestJson(),
      );
      return response.statusCode == 200;
    } catch (e) {
      debugPrint('Error updating profile: $e');
      return false;
    }
  }

  /// `PUT /users/me/kyc` — submits driver KYC document URLs & vehicleInfo.
  static Future<UserProfile?> updateDriverKyc({
    String? idCardImageUrl,
    String? idCardBackUrl,
    String? driverLicenseUrl,
    String? vehicleRegUrl,
    String? vehicleInfo,
  }) async {
    try {
      final payload = <String, dynamic>{};
      if (idCardImageUrl != null && idCardImageUrl.isNotEmpty) {
        payload['idCardImageUrl'] = idCardImageUrl;
      }
      if (idCardBackUrl != null && idCardBackUrl.isNotEmpty) {
        payload['idCardBackUrl'] = idCardBackUrl;
      }
      if (driverLicenseUrl != null && driverLicenseUrl.isNotEmpty) {
        payload['driverLicenseUrl'] = driverLicenseUrl;
      }
      if (vehicleRegUrl != null && vehicleRegUrl.isNotEmpty) {
        payload['vehicleRegUrl'] = vehicleRegUrl;
      }
      if (vehicleInfo != null && vehicleInfo.isNotEmpty) {
        payload['vehicleInfo'] = vehicleInfo;
      }
      if (payload.isEmpty) return null;

      final response = await _client.put('/users/me/kyc', body: payload);
      if (response.statusCode == 200) {
        return UserProfile.fromJson(
          jsonDecode(utf8.decode(response.bodyBytes)),
        );
      }
    } catch (e) {
      debugPrint('Error updating driver KYC: $e');
    }
    return null;
  }

  /// `GET /api/notifications/unread-count` -> `{"unreadCount": N}`
  static Future<int> getUnreadNotificationCount([int? ignoredUserId]) async {
    try {
      final response = await _client.get('/api/notifications/unread-count');
      if (response.statusCode == 200) {
        final decoded = jsonDecode(utf8.decode(response.bodyBytes));
        if (decoded is Map<String, dynamic>) {
          return (decoded['unreadCount'] as num?)?.toInt() ?? 0;
        }
        if (decoded is int) return decoded;
      }
    } catch (e) {
      debugPrint('Lỗi đếm thông báo: $e');
    }
    return 0;
  }

  /// `GET /api/notifications/me`
  static Future<List<dynamic>> getMyNotifications([int? ignoredUserId]) async {
    try {
      final response = await _client.get('/api/notifications/me');
      if (response.statusCode == 200) {
        final decoded = jsonDecode(utf8.decode(response.bodyBytes));
        if (decoded is List) return decoded;
        if (decoded is Map<String, dynamic>) {
          if (decoded['content'] is List) return decoded['content'];
          if (decoded['data'] is List) return decoded['data'];
        }
      }
    } catch (e) {
      debugPrint('Lỗi lấy danh sách thông báo: $e');
    }
    return [];
  }

  /// `PUT /api/notifications/{logId}/read`
  static Future<bool> markNotificationAsRead(int logId) async {
    try {
      final response = await _client.put('/api/notifications/$logId/read');
      return response.statusCode == 200;
    } catch (e) {
      debugPrint('Lỗi khi đánh dấu đã đọc: $e');
      return false;
    }
  }

  /// `POST /shipments/payments/create-url` with JSON `{"shipmentId": id}` -> `{"paymentUrl": "..."}`
  static Future<String?> createVnPayPaymentUrl(int shipmentId) async {
    final response = await _client.post(
      '/shipments/payments/create-url',
      body: {'shipmentId': shipmentId},
    );
    if (response.statusCode == 200) {
      final decoded = jsonDecode(utf8.decode(response.bodyBytes));
      if (decoded is Map<String, dynamic> && decoded['paymentUrl'] != null) {
        return decoded['paymentUrl'].toString();
      }
    }
    return null;
  }

  /// `GET /shipments/{id}`
  static Future<Map<String, dynamic>?> getShipmentDetail(int shipmentId) async {
    try {
      final response = await _client.get('/shipments/$shipmentId');
      if (response.statusCode == 200) {
        final decoded = jsonDecode(utf8.decode(response.bodyBytes));
        if (decoded is Map<String, dynamic>) return decoded;
      }
    } catch (e) {
      debugPrint('Lỗi lấy chi tiết đơn hàng: $e');
    }
    return null;
  }

  /// `PUT /shipments/cancel/{id}`
  static Future<http.Response> cancelShipment(int shipmentId) {
    return _client.put('/shipments/cancel/$shipmentId');
  }

  /// `GET /shipments/vouchers/validate/{code}`
  static Future<http.Response> validateVoucher(String code) {
    final cleanCode = Uri.encodeComponent(code.trim().toUpperCase());
    return _client.get('/shipments/vouchers/validate/$cleanCode');
  }
}
