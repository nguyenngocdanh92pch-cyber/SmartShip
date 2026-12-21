import { useState, useEffect, useCallback } from 'react';
import {
  FaExclamationTriangle,
  FaCheckCircle,
  FaMotorcycle,
  FaRoute,
} from 'react-icons/fa';
import { MapContainer, TileLayer, Marker, Popup } from 'react-leaflet';
import 'leaflet/dist/leaflet.css';
import L from 'leaflet';
import api, { extractApiError } from '../services/api';

const MAPBOX_TOKEN = import.meta.env.VITE_MAPBOX_TOKEN || '';

function resolveMarkerType(status) {
  switch (String(status || '').toUpperCase()) {
    case 'DELIVERING':
      return 'green';
    case 'ACCEPTED':
    case 'PICKED_UP':
      return 'blue';
    default:
      return 'red';
  }
}

export default function LiveMonitoring() {
  const [liveData, setLiveData] = useState({
    onlineDrivers: 0,
    movingOrders: 0,
    alerts: [],
    mapData: [],
  });
  const [errorMsg, setErrorMsg] = useState('');

  const fetchLiveData = useCallback(async () => {
    try {
      const [shipRes, userStatsRes] = await Promise.all([
        api.get('/shipments/live'),
        api.get('/users/dashboard-stats').catch(() => ({ data: {} })),
      ]);

      const ship = shipRes.data || {};
      const activeDrivers = Number(userStatsRes.data?.activeDrivers ?? 0);

      const mapData = Array.isArray(ship.mapData)
        ? ship.mapData
            .filter(
              (item) =>
                typeof item.lat === 'number' && typeof item.lng === 'number',
            )
            .map((item) => ({
              id: item.id,
              pos: [item.lat, item.lng],
              type: resolveMarkerType(item.status),
              desc: `Đơn #SH-${item.id} (${item.status})`,
            }))
        : [];

      const alerts = Array.isArray(ship.alerts)
        ? ship.alerts.map((a) => ({
            id: a.id,
            pickupAddress: a.pickupAddress || 'Chưa rõ địa chỉ lấy hàng',
            createdAt: a.createdAt
              ? new Date(a.createdAt).toLocaleString('vi-VN')
              : '',
          }))
        : [];

      setLiveData({
        onlineDrivers: activeDrivers,
        movingOrders: Number(ship.movingOrders ?? 0),
        alerts,
        mapData,
      });
      setErrorMsg('');
    } catch (error) {
      setErrorMsg(extractApiError(error, 'Lỗi khi tải dữ liệu giám sát Live'));
    }
  }, []);

  useEffect(() => {
    const initialTimer = setTimeout(() => {
      void fetchLiveData();
    }, 0);
    const interval = setInterval(() => {
      void fetchLiveData();
    }, 5000);
    return () => {
      clearTimeout(initialTimer);
      clearInterval(interval);
    };
  }, [fetchLiveData]);

  const handleRepublishAlert = async (orderId) => {
    try {
      await api.put(`/shipments/republish/${orderId}`);
      alert(`Đã phát sóng lại đơn hàng #SH-${orderId} thành công!`);
      fetchLiveData();
    } catch (error) {
      alert(extractApiError(error, `Không thể phát lại đơn #SH-${orderId}`));
    }
  };

  const mapCenter = [10.7769, 106.7009];

  const createPulseIcon = (colorType) => {
    const colorHex =
      colorType === 'red'
        ? '#E53E3E'
        : colorType === 'green'
          ? '#38A169'
          : '#3182CE';
    return L.divIcon({
      className: 'custom-pulse-icon',
      html: `<div class="dot-${colorType}" style="width: 16px; height: 16px; border-radius: 50%; background-color: ${colorHex};"></div>`,
      iconSize: [16, 16],
      iconAnchor: [8, 8],
    });
  };

  const tileUrl = MAPBOX_TOKEN
    ? `https://api.mapbox.com/styles/v1/mapbox/streets-v12/tiles/256/{z}/{x}/{y}@2x?access_token=${MAPBOX_TOKEN}`
    : 'https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png';

  const tileAttribution = MAPBOX_TOKEN
    ? 'Map data &copy; <a href="https://www.mapbox.com/">Mapbox</a>'
    : '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a>';

  return (
    <div style={{ paddingBottom: '50px' }}>
      <style>
        {`
          @keyframes pulse-red { 0% { box-shadow: 0 0 0 0 rgba(229, 62, 62, 0.7); } 70% { box-shadow: 0 0 0 15px rgba(229, 62, 62, 0); } 100% { box-shadow: 0 0 0 0 rgba(229, 62, 62, 0); } }
          @keyframes pulse-green { 0% { box-shadow: 0 0 0 0 rgba(56, 161, 105, 0.7); } 70% { box-shadow: 0 0 0 15px rgba(56, 161, 105, 0); } 100% { box-shadow: 0 0 0 0 rgba(56, 161, 105, 0); } }
          @keyframes pulse-blue { 0% { box-shadow: 0 0 0 0 rgba(49, 130, 206, 0.7); } 70% { box-shadow: 0 0 0 15px rgba(49, 130, 206, 0); } 100% { box-shadow: 0 0 0 0 rgba(49, 130, 206, 0); } }
          .dot-red { animation: pulse-red 2s infinite; }
          .dot-green { animation: pulse-green 2s infinite; }
          .dot-blue { animation: pulse-blue 2s infinite; }
          .leaflet-container { z-index: 1; border-radius: 12px; }
        `}
      </style>

      <h1 style={{ color: '#2D3748', marginBottom: '25px', display: 'flex', alignItems: 'center', gap: '10px' }}>
        Giám sát Vận hành (Live Operations)
      </h1>

      {errorMsg && (
        <div role="alert" style={styles.errorAlert}>
          {errorMsg}
        </div>
      )}

      <div style={styles.kpiGrid}>
        <div style={styles.kpiCard}>
          <div style={{ ...styles.kpiIconBox, backgroundColor: '#EBF8FF', color: '#3182CE' }}>
            <FaMotorcycle size={24} />
          </div>
          <div>
            <p style={styles.kpiLabel}>Tài xế đang hoạt động</p>
            <h2 style={styles.kpiValue}>{liveData.onlineDrivers}</h2>
          </div>
        </div>
        <div style={styles.kpiCard}>
          <div style={{ ...styles.kpiIconBox, backgroundColor: '#C6F6D5', color: '#38A169' }}>
            <FaRoute size={24} />
          </div>
          <div>
            <p style={styles.kpiLabel}>Đơn đang di chuyển</p>
            <h2 style={styles.kpiValue}>{liveData.movingOrders}</h2>
          </div>
        </div>
        <div style={styles.kpiCard}>
          <div style={{ ...styles.kpiIconBox, backgroundColor: '#FFF5F5', color: '#E53E3E' }}>
            <FaExclamationTriangle size={24} />
          </div>
          <div>
            <p style={styles.kpiLabel}>Sự cố kẹt đơn</p>
            <h2 style={styles.kpiValue}>{liveData.alerts.length}</h2>
          </div>
        </div>
      </div>

      <div style={{ display: 'flex', gap: '20px', height: '600px' }}>
        <div style={{ flex: 2, position: 'relative', border: '1px solid #E2E8F0', borderRadius: '12px' }}>
          <MapContainer center={mapCenter} zoom={14} style={{ width: '100%', height: '100%' }}>
            <TileLayer url={tileUrl} attribution={tileAttribution} />
            {liveData.mapData.map((order) => (
              <Marker
                key={`order-${order.id}`}
                position={order.pos}
                icon={createPulseIcon(order.type)}
              >
                <Popup>{order.desc}</Popup>
              </Marker>
            ))}
          </MapContainer>

          <div
            style={{
              position: 'absolute',
              top: '15px',
              right: '15px',
              backgroundColor: 'rgba(255,255,255,0.95)',
              padding: '10px 15px',
              borderRadius: '8px',
              boxShadow: '0 2px 10px rgba(0,0,0,0.1)',
              zIndex: 1000,
            }}
          >
            <h4 style={{ margin: '0 0 10px 0', fontSize: '13px' }}>Chú giải</h4>
            <div style={{ display: 'flex', alignItems: 'center', gap: '10px', fontSize: '12px', marginBottom: '8px' }}>
              <div style={{ width: '12px', height: '12px', borderRadius: '50%', backgroundColor: '#38A169' }} />
              Đang giao hàng
            </div>
            <div style={{ display: 'flex', alignItems: 'center', gap: '10px', fontSize: '12px', marginBottom: '8px' }}>
              <div style={{ width: '12px', height: '12px', borderRadius: '50%', backgroundColor: '#3182CE' }} />
              Đã nhận / Đang lấy hàng
            </div>
            <div style={{ display: 'flex', alignItems: 'center', gap: '10px', fontSize: '12px' }}>
              <div style={{ width: '12px', height: '12px', borderRadius: '50%', backgroundColor: '#E53E3E' }} />
              Đơn kẹt khẩn cấp
            </div>
          </div>
        </div>

        <div
          style={{
            flex: 1,
            backgroundColor: 'white',
            borderRadius: '12px',
            padding: '20px',
            boxShadow: '0 4px 6px rgba(0,0,0,0.05)',
            overflowY: 'auto',
            border: '1px solid #E2E8F0',
          }}
        >
          <h3
            style={{
              color: '#E53E3E',
              borderBottom: '2px solid #FEFCBF',
              paddingBottom: '10px',
              display: 'flex',
              alignItems: 'center',
              gap: '10px',
              marginTop: 0,
            }}
          >
            <FaExclamationTriangle /> Cần Xử Lý Ngay
          </h3>

          {liveData.alerts.length > 0 ? (
            liveData.alerts.map((alertItem) => (
              <div
                key={alertItem.id}
                style={{
                  marginTop: '15px',
                  borderLeft: '3px solid #E53E3E',
                  backgroundColor: '#FFF5F5',
                  padding: '15px',
                  borderRadius: '0 8px 8px 0',
                }}
              >
                <div style={{ display: 'flex', justifyContent: 'space-between' }}>
                  <p style={{ color: '#4A5568', fontWeight: 'bold', margin: '0 0 5px 0' }}>
                    #SH-{alertItem.id}
                  </p>
                  <span style={{ fontSize: '11px', color: '#A0AEC0' }}>
                    {alertItem.createdAt}
                  </span>
                </div>
                <p style={{ fontSize: '13px', color: '#4A5568', margin: '0 0 8px 0' }}>
                  Điểm lấy: <strong>{alertItem.pickupAddress}</strong>
                </p>
                <p style={{ fontSize: '13px', color: '#E53E3E', margin: '0 0 12px 0', fontWeight: 'bold' }}>
                  Đơn chờ tài xế quá 10 phút
                </p>

                <div style={{ display: 'flex', gap: '10px' }}>
                  <button
                    onClick={() => handleRepublishAlert(alertItem.id)}
                    style={styles.actionBtn}
                  >
                    Phát đơn lại
                  </button>
                </div>
              </div>
            ))
          ) : (
            <p style={{ color: '#38A169', fontSize: '14px', display: 'flex', alignItems: 'center', gap: '5px' }}>
              <FaCheckCircle /> Hệ thống ổn định. Không có đơn kẹt.
            </p>
          )}
        </div>
      </div>
    </div>
  );
}

const styles = {
  errorAlert: {
    backgroundColor: '#FFF5F5',
    border: '1px solid #FEB2B2',
    color: '#C53030',
    padding: '12px 16px',
    borderRadius: '8px',
    marginBottom: '20px',
  },
  kpiGrid: { display: 'grid', gridTemplateColumns: 'repeat(3, 1fr)', gap: '20px', marginBottom: '25px' },
  kpiCard: { display: 'flex', alignItems: 'center', backgroundColor: 'white', padding: '15px 20px', borderRadius: '12px', border: '1px solid #E2E8F0' },
  kpiIconBox: { width: '50px', height: '50px', borderRadius: '12px', display: 'flex', justifyContent: 'center', alignItems: 'center', marginRight: '15px' },
  kpiLabel: { margin: 0, color: '#718096', fontSize: '13px', fontWeight: 'bold' },
  kpiValue: { margin: '5px 0 0 0', color: '#2D3748', fontSize: '24px' },
  actionBtn: { backgroundColor: '#DD6B20', color: 'white', border: 'none', padding: '8px 12px', borderRadius: '5px', cursor: 'pointer', fontWeight: 'bold', fontSize: '12px', flex: 1 },
};
