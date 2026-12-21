import 'dart:async';
import 'dart:convert';
import 'package:flutter/foundation.dart';
import 'package:http/http.dart' as http;
import '../utils/api_config.dart';
import '../utils/session_manager.dart';

/// Centralized authenticated HTTP client for SmartShip Flutter app.
/// - Attaches `Authorization: Bearer <accessToken>` on all protected requests.
/// - Automatically rotates tokens via `POST /auth/refresh` on HTTP 401 with
///   single-flight deduplication across concurrent requests.
/// - Invokes [onSessionExpired] if refresh fails or token is revoked.
class AuthHttpClient {
  AuthHttpClient({
    http.Client? innerClient,
    String? baseUrl,
    this.onSessionExpired,
  }) : _client = innerClient ?? http.Client(),
       _baseUrl = baseUrl ?? ApiConfig.baseUrl;

  static AuthHttpClient instance = AuthHttpClient();

  http.Client _client;
  String _baseUrl;
  VoidCallback? onSessionExpired;

  Completer<bool>? _refreshCompleter;

  void configure({
    http.Client? innerClient,
    String? baseUrl,
    VoidCallback? onSessionExpired,
  }) {
    if (innerClient != null) _client = innerClient;
    if (baseUrl != null) _baseUrl = baseUrl;
    if (onSessionExpired != null) this.onSessionExpired = onSessionExpired;
  }

  Uri buildUri(String path, [Map<String, String>? queryParameters]) {
    final normalizedPath = path.startsWith('/') ? path : '/$path';
    final base = Uri.parse('$_baseUrl$normalizedPath');
    if (queryParameters == null || queryParameters.isEmpty) {
      return base;
    }
    return base.replace(
      queryParameters: {...base.queryParameters, ...queryParameters},
    );
  }

  Future<Map<String, String>> _buildAuthHeaders({
    Map<String, String>? extra,
    bool jsonContentType = false,
  }) async {
    final token = await SessionManager.getToken();
    return {
      if (jsonContentType) 'Content-Type': 'application/json; charset=UTF-8',
      if (token != null && token.isNotEmpty) 'Authorization': 'Bearer $token',
      ...?extra,
    };
  }

  Future<http.Response> get(
    String path, {
    Map<String, String>? queryParameters,
    Map<String, String>? headers,
    Duration timeout = const Duration(seconds: 20),
  }) {
    return _sendWithRetry(() async {
      final authHeaders = await _buildAuthHeaders(extra: headers);
      return _client
          .get(buildUri(path, queryParameters), headers: authHeaders)
          .timeout(timeout);
    });
  }

  Future<http.Response> post(
    String path, {
    Object? body,
    Map<String, String>? queryParameters,
    Map<String, String>? headers,
    bool authenticated = true,
    Duration timeout = const Duration(seconds: 20),
  }) {
    Future<http.Response> exec() async {
      final reqHeaders = authenticated
          ? await _buildAuthHeaders(extra: headers, jsonContentType: body != null)
          : {
              if (body != null)
                'Content-Type': 'application/json; charset=UTF-8',
              ...?headers,
            };
      return _client
          .post(
            buildUri(path, queryParameters),
            headers: reqHeaders,
            body: body is String || body == null ? body : jsonEncode(body),
          )
          .timeout(timeout);
    }

    return authenticated ? _sendWithRetry(exec) : exec();
  }

  Future<http.Response> put(
    String path, {
    Object? body,
    Map<String, String>? queryParameters,
    Map<String, String>? headers,
    Duration timeout = const Duration(seconds: 20),
  }) {
    return _sendWithRetry(() async {
      final authHeaders = await _buildAuthHeaders(
        extra: headers,
        jsonContentType: body != null,
      );
      return _client
          .put(
            buildUri(path, queryParameters),
            headers: authHeaders,
            body: body is String || body == null ? body : jsonEncode(body),
          )
          .timeout(timeout);
    });
  }

  Future<http.Response> sendMultipart(
    String method,
    String path, {
    Map<String, String>? fields,
    List<http.MultipartFile>? files,
    Duration timeout = const Duration(seconds: 30),
  }) async {
    Future<http.Response> exec() async {
      final request = http.MultipartRequest(method, buildUri(path));
      final token = await SessionManager.getToken();
      if (token != null && token.isNotEmpty) {
        request.headers['Authorization'] = 'Bearer $token';
      }
      if (fields != null) {
        request.fields.addAll(fields);
      }
      if (files != null) {
        request.files.addAll(files);
      }
      final streamed = await _client.send(request).timeout(timeout);
      return http.Response.fromStream(streamed);
    }

    final firstResponse = await exec();
    if (firstResponse.statusCode != 401) {
      return firstResponse;
    }

    final refreshed = await _tryRefreshToken();
    if (!refreshed) {
      return firstResponse;
    }
    return exec();
  }

  Future<http.Response> _sendWithRetry(
    Future<http.Response> Function() execute,
  ) async {
    final response = await execute();
    if (response.statusCode != 401) {
      return response;
    }

    final refreshed = await _tryRefreshToken();
    if (!refreshed) {
      return response;
    }
    return execute();
  }

  Future<bool> _tryRefreshToken() async {
    if (_refreshCompleter != null) {
      return _refreshCompleter!.future;
    }

    final completer = Completer<bool>();
    _refreshCompleter = completer;

    try {
      final refreshToken = await SessionManager.getRefreshToken();
      if (refreshToken == null || refreshToken.isEmpty) {
        await SessionManager.logout();
        onSessionExpired?.call();
        completer.complete(false);
        return false;
      }

      final response = await _client
          .post(
            buildUri('/auth/refresh'),
            headers: const {'Content-Type': 'application/json; charset=UTF-8'},
            body: jsonEncode({'refreshToken': refreshToken}),
          )
          .timeout(const Duration(seconds: 15));

      if (response.statusCode == 200) {
        final data = jsonDecode(utf8.decode(response.bodyBytes));
        final newAccess = data['token']?.toString();
        final newRefresh = data['refreshToken']?.toString();
        if (newAccess != null && newAccess.isNotEmpty) {
          await SessionManager.updateTokens(
            accessToken: newAccess,
            refreshToken: newRefresh,
          );
          completer.complete(true);
          return true;
        }
      }

      await SessionManager.logout();
      onSessionExpired?.call();
      completer.complete(false);
      return false;
    } catch (_) {
      await SessionManager.logout();
      onSessionExpired?.call();
      completer.complete(false);
      return false;
    } finally {
      _refreshCompleter = null;
    }
  }

  static String extractErrorMessage(
    http.Response response, {
    String fallback = 'Đã xảy ra lỗi, vui lòng thử lại.',
  }) {
    try {
      final decoded = jsonDecode(utf8.decode(response.bodyBytes));
      if (decoded is Map<String, dynamic>) {
        if (decoded['message'] != null &&
            decoded['message'].toString().trim().isNotEmpty) {
          return decoded['message'].toString();
        }
        if (decoded['fieldErrors'] is Map &&
            (decoded['fieldErrors'] as Map).isNotEmpty) {
          return (decoded['fieldErrors'] as Map).values.first.toString();
        }
      }
    } catch (_) {
      // ignore non-JSON bodies
    }
    return fallback;
  }
}
