import 'dart:convert';
import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';
import 'package:shared_preferences/shared_preferences.dart';
import 'package:myapp_new/core/services/auth_http_client.dart';
import 'package:myapp_new/core/utils/session_manager.dart';

void main() {
  TestWidgetsFlutterBinding.ensureInitialized();

  setUp(() async {
    SharedPreferences.setMockInitialValues({});
  });

  group('AuthHttpClient', () {
    test('attaches Authorization Bearer header and never sends X-User-Id', () async {
      await SessionManager.saveUserSession(
        102,
        'access-123',
        refreshToken: 'refresh-123',
        role: 'SENDER',
      );

      Map<String, String>? capturedHeaders;
      Uri? capturedUri;

      final mockClient = MockClient((request) async {
        capturedHeaders = request.headers;
        capturedUri = request.url;
        return http.Response(jsonEncode({'ok': true}), 200);
      });

      final client = AuthHttpClient(
        innerClient: mockClient,
        baseUrl: 'http://localhost:8080',
      );

      final res = await client.get('/users/me');
      expect(res.statusCode, 200);
      expect(capturedUri.toString(), 'http://localhost:8080/users/me');
      expect(capturedHeaders?['Authorization'], 'Bearer access-123');
      expect(capturedHeaders?.containsKey('X-User-Id'), isFalse);
    });

    test('single-flight refreshes token once on concurrent 401 and retries both', () async {
      await SessionManager.saveUserSession(
        104,
        'expired-access',
        refreshToken: 'refresh-v1',
        role: 'DRIVER',
      );

      int refreshCalls = 0;
      final mockClient = MockClient((request) async {
        if (request.url.path == '/auth/refresh') {
          refreshCalls++;
          final body = jsonDecode(request.body) as Map<String, dynamic>;
          expect(body['refreshToken'], 'refresh-v1');
          return http.Response(
            jsonEncode({
              'token': 'fresh-access',
              'refreshToken': 'refresh-v2',
            }),
            200,
          );
        }

        if (request.headers['Authorization'] == 'Bearer fresh-access') {
          return http.Response(jsonEncode({'path': request.url.path}), 200);
        }
        return http.Response(jsonEncode({'error': 'INVALID_TOKEN'}), 401);
      });

      final client = AuthHttpClient(
        innerClient: mockClient,
        baseUrl: 'http://localhost:8080',
      );

      final results = await Future.wait([
        client.get('/shipments/available'),
        client.get('/shipments/wallet/my-wallet'),
      ]);

      expect(refreshCalls, 1);
      expect(results[0].statusCode, 200);
      expect(results[1].statusCode, 200);
      expect(await SessionManager.getToken(), 'fresh-access');
      expect(await SessionManager.getRefreshToken(), 'refresh-v2');
    });

    test('clears session and invokes onSessionExpired when refresh fails', () async {
      await SessionManager.saveUserSession(
        104,
        'expired-access',
        refreshToken: 'revoked-refresh',
        role: 'DRIVER',
      );

      bool expiredCalled = false;
      final mockClient = MockClient((request) async {
        return http.Response(jsonEncode({'error': 'TOKEN_REVOKED'}), 401);
      });

      final client = AuthHttpClient(
        innerClient: mockClient,
        baseUrl: 'http://localhost:8080',
        onSessionExpired: () => expiredCalled = true,
      );

      final res = await client.get('/users/me');
      expect(res.statusCode, 401);
      expect(expiredCalled, isTrue);
      expect(await SessionManager.getToken(), isNull);
      expect(await SessionManager.getRefreshToken(), isNull);
    });

    test('extractErrorMessage reads message or first fieldError', () {
      final r1 = http.Response(
        jsonEncode({'message': 'Tài khoản bị khóa'}),
        403,
        headers: {'content-type': 'application/json; charset=utf-8'},
      );
      expect(AuthHttpClient.extractErrorMessage(r1), 'Tài khoản bị khóa');

      final r2 = http.Response(
        jsonEncode({
          'fieldErrors': {'phoneNumber': 'Số điện thoại không hợp lệ'},
        }),
        400,
        headers: {'content-type': 'application/json; charset=utf-8'},
      );
      expect(
        AuthHttpClient.extractErrorMessage(r2),
        'Số điện thoại không hợp lệ',
      );
    });
  });
}
