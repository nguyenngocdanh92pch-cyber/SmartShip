import 'dart:convert';
import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';
import 'package:shared_preferences/shared_preferences.dart';
import 'package:myapp_new/core/services/api_service.dart';
import 'package:myapp_new/core/services/auth_http_client.dart';
import 'package:myapp_new/core/utils/api_config.dart';
import 'package:myapp_new/core/utils/session_manager.dart';
import 'package:myapp_new/core/utils/vnpay_helper.dart';

void main() {
  TestWidgetsFlutterBinding.ensureInitialized();

  setUp(() async {
    SharedPreferences.setMockInitialValues({});
    await SessionManager.saveUserSession(
      102,
      'sender-jwt',
      refreshToken: 'sender-refresh',
      role: 'SENDER',
    );
  });

  group('ApiService contract tests', () {
    test('getProfile calls GET /users/me without userId query and parses totalOrders', () async {
      Uri? capturedUri;
      AuthHttpClient.instance = AuthHttpClient(
        baseUrl: 'http://localhost:8080',
        innerClient: MockClient((request) async {
          capturedUri = request.url;
          expect(request.headers['Authorization'], 'Bearer sender-jwt');
          return http.Response(
            jsonEncode({
              'userId': 102,
              'fullName': 'Nguyen Van A',
              'phone': '0902000001',
              'role': 'SENDER',
              'rewardPoints': 25000,
              'totalOrders': 42,
              'tier': 'DIAMOND',
              'status': 'ACTIVE',
            }),
            200,
          );
        }),
      );

      final profile = await ApiService.getProfile();
      expect(capturedUri.toString(), 'http://localhost:8080/users/me');
      expect(profile, isNotNull);
      expect(profile!.totalOrders, 42);
      expect(profile.tier, 'DIAMOND');
    });

    test('getUnreadNotificationCount calls /api/notifications/unread-count and parses JSON', () async {
      Uri? capturedUri;
      AuthHttpClient.instance = AuthHttpClient(
        baseUrl: 'http://localhost:8080',
        innerClient: MockClient((request) async {
          capturedUri = request.url;
          return http.Response(jsonEncode({'unreadCount': 7}), 200);
        }),
      );

      final count = await ApiService.getUnreadNotificationCount();
      expect(
        capturedUri.toString(),
        'http://localhost:8080/api/notifications/unread-count',
      );
      expect(count, 7);
    });

    test('createVnPayPaymentUrl calls POST /shipments/payments/create-url with JSON shipmentId', () async {
      String? capturedMethod;
      String? capturedPath;
      Map<String, dynamic>? capturedBody;

      AuthHttpClient.instance = AuthHttpClient(
        baseUrl: 'http://localhost:8080',
        innerClient: MockClient((request) async {
          capturedMethod = request.method;
          capturedPath = request.url.path;
          capturedBody = jsonDecode(request.body) as Map<String, dynamic>;
          return http.Response(
            jsonEncode({'paymentUrl': 'https://sandbox.vnpayment.vn/pay?id=1'}),
            200,
          );
        }),
      );

      final url = await ApiService.createVnPayPaymentUrl(107);
      expect(capturedMethod, 'POST');
      expect(capturedPath, '/shipments/payments/create-url');
      expect(capturedBody, {'shipmentId': 107});
      expect(url, 'https://sandbox.vnpayment.vn/pay?id=1');
    });

    test('logout calls POST /auth/logout with refreshToken and clears SessionManager', () async {
      Map<String, dynamic>? logoutPayload;
      AuthHttpClient.instance = AuthHttpClient(
        baseUrl: 'http://localhost:8080',
        innerClient: MockClient((request) async {
          expect(request.url.path, '/auth/logout');
          expect(request.headers['Authorization'], 'Bearer sender-jwt');
          logoutPayload = jsonDecode(request.body) as Map<String, dynamic>;
          return http.Response(jsonEncode({'message': 'ok'}), 200);
        }),
      );

      await ApiService.logout();
      expect(logoutPayload, {'refreshToken': 'sender-refresh'});
      expect(await SessionManager.getToken(), isNull);
    });

    test('fetchFirebaseCustomToken calls POST /auth/firebase-token with Bearer JWT', () async {
      String? capturedMethod;
      String? capturedPath;
      String? capturedAuth;

      AuthHttpClient.instance = AuthHttpClient(
        baseUrl: 'http://localhost:8080',
        innerClient: MockClient((request) async {
          capturedMethod = request.method;
          capturedPath = request.url.path;
          capturedAuth = request.headers['Authorization'];
          return http.Response(
            jsonEncode({
              'customToken': 'firebase-jwt-xyz',
              'uid': '102',
              'expiresInSeconds': 3600,
            }),
            200,
          );
        }),
      );

      final token = await ApiService.fetchFirebaseCustomToken();
      expect(capturedMethod, 'POST');
      expect(capturedPath, '/auth/firebase-token');
      expect(capturedAuth, 'Bearer sender-jwt');
      expect(token, 'firebase-jwt-xyz');
    });

    test('updateDriverKyc calls PUT /users/me/kyc with document URLs and vehicleInfo', () async {
      String? capturedMethod;
      String? capturedPath;
      Map<String, dynamic>? capturedBody;

      AuthHttpClient.instance = AuthHttpClient(
        baseUrl: 'http://localhost:8080',
        innerClient: MockClient((request) async {
          capturedMethod = request.method;
          capturedPath = request.url.path;
          capturedBody = jsonDecode(request.body) as Map<String, dynamic>;
          return http.Response(
            jsonEncode({
              'userId': 205,
              'fullName': 'Driver A',
              'role': 'DRIVER',
              'status': 'PENDING',
              'idCardImageUrl': 'https://storage.googleapis.com/b/id.jpg',
              'driverLicenseUrl': 'https://storage.googleapis.com/b/lic.jpg',
              'vehicleInfo': '{"make":"Wave","plate":"59A-12345"}',
            }),
            200,
          );
        }),
      );

      final updated = await ApiService.updateDriverKyc(
        idCardImageUrl: 'https://storage.googleapis.com/b/id.jpg',
        driverLicenseUrl: 'https://storage.googleapis.com/b/lic.jpg',
        vehicleInfo: '{"make":"Wave","plate":"59A-12345"}',
      );
      expect(capturedMethod, 'PUT');
      expect(capturedPath, '/users/me/kyc');
      expect(capturedBody, {
        'idCardImageUrl': 'https://storage.googleapis.com/b/id.jpg',
        'driverLicenseUrl': 'https://storage.googleapis.com/b/lic.jpg',
        'vehicleInfo': '{"make":"Wave","plate":"59A-12345"}',
      });
      expect(updated, isNotNull);
      expect(updated!.idCardImageUrl, 'https://storage.googleapis.com/b/id.jpg');
    });
  });

  group('ApiConfig & VnPayHelper', () {
    test('buildWsLocationUrl converts http/https cleanly without double scheme', () {
      expect(
        ApiConfig.buildWsLocationUrl('http://192.168.1.12:8080'),
        'ws://192.168.1.12:8080/ws-location',
      );
      expect(
        ApiConfig.buildWsLocationUrl('https://api.smartship.vn'),
        'wss://api.smartship.vn/ws-location',
      );
    });

    test('VnPayHelper only marks vnpay-return with vnp_ResponseCode=00 as success', () {
      final ok = VnPayHelper.inspectReturnUrl(
        'http://localhost:8080/shipments/payments/vnpay-return?vnp_ResponseCode=00&vnp_TxnRef=107',
      );
      expect(ok.isReturnUrl, isTrue);
      expect(ok.isSuccessCode, isTrue);

      final cancelled = VnPayHelper.inspectReturnUrl(
        'http://localhost:8080/shipments/payments/vnpay-return?vnp_ResponseCode=24&vnp_TxnRef=107',
      );
      expect(cancelled.isReturnUrl, isTrue);
      expect(cancelled.isSuccessCode, isFalse);

      final intermediate = VnPayHelper.inspectReturnUrl(
        'https://sandbox.vnpayment.vn/paymentv2/vpcpay.html?vnp_Amount=5000000',
      );
      expect(intermediate.isReturnUrl, isFalse);
      expect(intermediate.isSuccessCode, isFalse);
    });
  });
}
