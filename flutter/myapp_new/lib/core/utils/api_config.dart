class ApiConfig {
  /// Configure via `--dart-define=API_BASE_URL=https://api.example.com`
  static const String baseUrl = String.fromEnvironment(
    'API_BASE_URL',
    defaultValue: 'http://192.168.1.12:8080',
  );

  /// Configure via `--dart-define=MAPBOX_TOKEN=pk.xxx`
  static const String mapboxToken = String.fromEnvironment(
    'MAPBOX_TOKEN',
    defaultValue: '',
  );

  /// Builds a valid native WebSocket URL (`ws://` or `wss://`) for `/ws-location`.
  static String buildWsLocationUrl([String? overrideBaseUrl]) {
    final uri = Uri.parse(overrideBaseUrl ?? baseUrl);
    final wsScheme = uri.scheme == 'https' ? 'wss' : 'ws';
    return uri
        .replace(scheme: wsScheme, path: '/ws-location', query: null)
        .toString();
  }

  /// Map tile template: uses Mapbox when `MAPBOX_TOKEN` is supplied via dart-define,
  /// otherwise falls back to OpenStreetMap tiles without hardcoding secrets.
  static String mapTileUrl({String mapboxStyle = 'streets-v12'}) {
    if (mapboxToken.isNotEmpty) {
      return 'https://api.mapbox.com/styles/v1/mapbox/$mapboxStyle/tiles/256/{z}/{x}/{y}@2x?access_token=$mapboxToken';
    }
    return 'https://tile.openstreetmap.org/{z}/{x}/{y}.png';
  }
}
