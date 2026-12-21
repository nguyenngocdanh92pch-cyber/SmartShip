class VnPayCallbackStatus {
  final bool isReturnUrl;
  final bool isSuccessCode;
  final String? responseCode;

  const VnPayCallbackStatus({
    required this.isReturnUrl,
    required this.isSuccessCode,
    this.responseCode,
  });
}

class VnPayHelper {
  /// Evaluates a WebView redirect URL from VNPay.
  /// Only reports `isSuccessCode == true` when the URL hits `/shipments/payments/vnpay-return`
  /// AND explicitly carries `vnp_ResponseCode=00`.
  static VnPayCallbackStatus inspectReturnUrl(String rawUrl) {
    final uri = Uri.tryParse(rawUrl);
    if (uri == null) {
      return const VnPayCallbackStatus(isReturnUrl: false, isSuccessCode: false);
    }

    final isReturn = uri.path.contains('/shipments/payments/vnpay-return');
    if (!isReturn) {
      return const VnPayCallbackStatus(isReturnUrl: false, isSuccessCode: false);
    }

    final code = uri.queryParameters['vnp_ResponseCode'];
    return VnPayCallbackStatus(
      isReturnUrl: true,
      isSuccessCode: code == '00',
      responseCode: code,
    );
  }
}
