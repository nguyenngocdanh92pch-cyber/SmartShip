import 'dart:convert';
import 'package:flutter/material.dart';
import 'package:flutter_map/flutter_map.dart';
import 'package:latlong2/latlong.dart';
import 'package:stomp_dart_client/stomp.dart';
import 'package:stomp_dart_client/stomp_config.dart';
import 'package:stomp_dart_client/stomp_frame.dart';
import '../../../../core/theme/app_colors.dart';
import '../../../../core/utils/api_config.dart';
import '../../../../core/utils/session_manager.dart';

class LiveTrackingScreen extends StatefulWidget {
  final int driverId;
  final String deliveryAddress;
  final double deliveryLat;
  final double deliveryLng;

  const LiveTrackingScreen({
    super.key,
    required this.driverId,
    required this.deliveryAddress,
    required this.deliveryLat,
    required this.deliveryLng,
  });

  @override
  State<LiveTrackingScreen> createState() => _LiveTrackingScreenState();
}

class _LiveTrackingScreenState extends State<LiveTrackingScreen> {
  final MapController _mapController = MapController();
  StompClient? _stompClient;
  LatLng? _driverLocation;
  String? _connectionError;

  @override
  void initState() {
    super.initState();
    _connectWebSocket();
  }

  Future<void> _connectWebSocket() async {
    final token = await SessionManager.getToken();
    if (token == null || token.isEmpty) {
      if (mounted) {
        setState(() {
          _connectionError = 'Phiên đăng nhập hết hạn. Vui lòng đăng nhập lại.';
        });
      }
      return;
    }

    final wsUrl = ApiConfig.buildWsLocationUrl();
    _stompClient = StompClient(
      config: StompConfig(
        url: wsUrl,
        stompConnectHeaders: {'Authorization': 'Bearer $token'},
        webSocketConnectHeaders: {'Authorization': 'Bearer $token'},
        onConnect: _onConnect,
        onStompError: (StompFrame frame) {
          debugPrint('STOMP error: ${frame.body}');
          if (mounted) {
            setState(() {
              _connectionError = 'Không thể xác thực kết nối định vị thời gian thực.';
            });
          }
        },
        onWebSocketError: (dynamic error) {
          debugPrint('WebSocket error: $error');
        },
      ),
    );
    _stompClient?.activate();
  }

  void _onConnect(StompFrame frame) {
    debugPrint('Đã kết nối WebSocket STOMP thành công!');
    _stompClient?.subscribe(
      destination: '/topic/driver/${widget.driverId}',
      callback: (StompFrame frame) {
        if (frame.body != null) {
          final Map<String, dynamic> data = jsonDecode(frame.body!);
          final lat = (data['lat'] as num?)?.toDouble();
          final lng = (data['lng'] as num?)?.toDouble();
          if (lat != null && lng != null && mounted) {
            setState(() {
              _driverLocation = LatLng(lat, lng);
              _connectionError = null;
            });
            _mapController.move(_driverLocation!, 15.0);
          }
        }
      },
    );
  }

  @override
  void dispose() {
    _stompClient?.deactivate();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final deliveryPoint = LatLng(widget.deliveryLat, widget.deliveryLng);

    return Scaffold(
      appBar: AppBar(
        title: const Text('Tài xế đang trên đường'),
        backgroundColor: AppColors.primary,
        foregroundColor: Colors.white,
      ),
      body: _connectionError != null
          ? Center(
              child: Padding(
                padding: const EdgeInsets.all(24),
                child: Text(
                  _connectionError!,
                  textAlign: TextAlign.center,
                  style: const TextStyle(color: Colors.redAccent, fontSize: 15),
                ),
              ),
            )
          : _driverLocation == null
          ? const Center(
              child: Column(
                mainAxisAlignment: MainAxisAlignment.center,
                children: [
                  CircularProgressIndicator(),
                  SizedBox(height: 16),
                  Text('Đang kết nối định vị tài xế...'),
                ],
              ),
            )
          : FlutterMap(
              mapController: _mapController,
              options: MapOptions(
                initialCenter: _driverLocation!,
                initialZoom: 15.0,
              ),
              children: [
                TileLayer(
                  urlTemplate: ApiConfig.mapTileUrl(mapboxStyle: 'streets-v12'),
                  userAgentPackageName: 'com.smartship.customer',
                ),
                PolylineLayer(
                  polylines: [
                    Polyline(
                      points: [_driverLocation!, deliveryPoint],
                      color: Colors.blueAccent.withValues(alpha: 0.6),
                      strokeWidth: 4.0,
                      pattern: StrokePattern.dashed(segments: [10.0, 10.0]),
                    ),
                  ],
                ),
                MarkerLayer(
                  markers: [
                    Marker(
                      point: deliveryPoint,
                      width: 50,
                      height: 50,
                      child: const Icon(
                        Icons.location_on,
                        color: Colors.red,
                        size: 40,
                      ),
                    ),
                    Marker(
                      point: _driverLocation!,
                      width: 60,
                      height: 60,
                      child: Container(
                        decoration: const BoxDecoration(
                          color: Colors.white,
                          shape: BoxShape.circle,
                          boxShadow: [
                            BoxShadow(color: Colors.black26, blurRadius: 5),
                          ],
                        ),
                        child: const Icon(
                          Icons.motorcycle,
                          color: Colors.blue,
                          size: 30,
                        ),
                      ),
                    ),
                  ],
                ),
              ],
            ),
    );
  }
}
