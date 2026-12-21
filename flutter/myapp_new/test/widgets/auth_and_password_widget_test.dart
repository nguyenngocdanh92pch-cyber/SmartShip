import 'dart:convert';
import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';
import 'package:shared_preferences/shared_preferences.dart';
import 'package:myapp_new/core/services/auth_http_client.dart';
import 'package:myapp_new/core/utils/session_manager.dart';
import 'package:myapp_new/features/auth/views/login_screen.dart';
import 'package:myapp_new/features/sender/profile/views/change_password_screen.dart';

void main() {
  TestWidgetsFlutterBinding.ensureInitialized();

  setUp(() async {
    SharedPreferences.setMockInitialValues({});
  });

  group('LoginScreen & ChangePasswordScreen Widget Tests', () {
    testWidgets('LoginScreen blocks ADMIN login on mobile and calls /auth/logout', (tester) async {
      tester.view.physicalSize = const Size(1080, 2400);
      tester.view.devicePixelRatio = 2.0;
      addTearDown(tester.view.reset);

      bool logoutCalled = false;
      AuthHttpClient.instance = AuthHttpClient(
        baseUrl: 'http://localhost:8080',
        innerClient: MockClient((request) async {
          if (request.url.path == '/auth/login') {
            return http.Response(
              jsonEncode({
                'token': 'admin-jwt',
                'refreshToken': 'admin-refresh',
                'role': 'ADMIN',
                'id': 1,
                'fullName': 'Admin',
                'phoneNumber': '0909999999',
              }),
              200,
            );
          }
          if (request.url.path == '/auth/logout') {
            logoutCalled = true;
            return http.Response(jsonEncode({'message': 'ok'}), 200);
          }
          return http.Response('{}', 404);
        }),
      );

      await tester.pumpWidget(const MaterialApp(home: LoginScreen()));
      await tester.pumpAndSettle();

      final fields = find.byType(TextField);
      await tester.enterText(fields.at(0), '0909999999');
      await tester.enterText(fields.at(1), 'Password@123');

      final loginBtn = find.text('ĐĂNG NHẬP');
      await tester.ensureVisible(loginBtn);
      await tester.tap(loginBtn);
      await tester.pumpAndSettle();

      expect(logoutCalled, isTrue);
      expect(await SessionManager.getToken(), isNull);
      expect(find.textContaining('SmartShip Admin Web'), findsOneWidget);
    });

    testWidgets('ChangePasswordScreen enforces min 8 chars and calls PUT /auth/me/password', (tester) async {
      tester.view.physicalSize = const Size(1080, 2400);
      tester.view.devicePixelRatio = 2.0;
      addTearDown(tester.view.reset);

      await SessionManager.saveUserSession(
        102,
        'sender-jwt',
        refreshToken: 'sender-refresh',
        role: 'SENDER',
      );

      String? calledMethod;
      String? calledPath;
      String? capturedAuth;

      AuthHttpClient.instance = AuthHttpClient(
        baseUrl: 'http://localhost:8080',
        innerClient: MockClient((request) async {
          calledMethod = request.method;
          calledPath = request.url.path;
          capturedAuth = request.headers['Authorization'];
          return http.Response(jsonEncode({'message': 'ok'}), 200);
        }),
      );

      await tester.pumpWidget(const MaterialApp(home: ChangePasswordScreen()));
      await tester.pumpAndSettle();

      final fields = find.byType(TextField);
      final submitBtn = find.text('XÁC NHẬN ĐỔI MẬT KHẨU');

      // Try 6 chars -> rejected by client validation (< 8)
      await tester.enterText(fields.at(0), 'OldPass123');
      await tester.enterText(fields.at(1), '123456');
      await tester.enterText(fields.at(2), '123456');
      await tester.ensureVisible(submitBtn);
      await tester.tap(submitBtn);
      await tester.pump();
      expect(calledPath, isNull);
      expect(find.textContaining('8 đến 64 ký tự'), findsOneWidget);

      // Valid 8+ chars -> calls PUT /auth/me/password and clears session
      await tester.enterText(fields.at(1), 'NewPass@123');
      await tester.enterText(fields.at(2), 'NewPass@123');
      await tester.ensureVisible(submitBtn);
      await tester.tap(submitBtn);
      await tester.pumpAndSettle();

      expect(calledMethod, 'PUT');
      expect(calledPath, '/auth/me/password');
      expect(capturedAuth, 'Bearer sender-jwt');
      expect(await SessionManager.getToken(), isNull);
    });
  });
}
