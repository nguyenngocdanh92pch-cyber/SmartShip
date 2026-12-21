import { useState, useEffect } from 'react';
import {
  FaSave,
  FaCogs,
  FaShieldAlt,
  FaArrowRight,
  FaMoneyBillWave,
  FaTrophy,
  FaInfoCircle,
} from 'react-icons/fa';
import api, { extractApiError } from '../services/api';

const TIER_ORDER = ['BRONZE', 'SILVER', 'GOLD', 'PLATINUM', 'DIAMOND'];

export default function SystemSettings() {
  const [activeTab, setActiveTab] = useState('operation');
  const [errorMsg, setErrorMsg] = useState('');
  const [successMsg, setSuccessMsg] = useState('');

  // Exact keys whitelisted by shipment-service SystemSettingController
  const [settings, setSettings] = useState({
    base_fare: '15000',
    price_per_km: '12000',
    min_fare: '20000',
    peak_hour_surcharge: '15',
    holiday_surcharge: '20',
    vehicle_motorbike: '1.0',
    vehicle_bike: '0.8',
    vehicle_car: '1.3',
    vehicle_van: '1.5',
    vehicle_truck: '2.0',
  });

  const [tierConfigs, setTierConfigs] = useState([]);
  const [loadingTiers, setLoadingTiers] = useState(true);

  useEffect(() => {
    let active = true;
    api
      .get('/shipments/settings')
      .then((res) => {
        if (!active) return;
        const data = res.data || {};
        if (Object.keys(data).length > 0) {
          setSettings((prev) => ({
            base_fare: data.base_fare ?? prev.base_fare,
            price_per_km: data.price_per_km ?? prev.price_per_km,
            min_fare: data.min_fare ?? prev.min_fare,
            peak_hour_surcharge:
              data.peak_hour_surcharge ?? prev.peak_hour_surcharge,
            holiday_surcharge: data.holiday_surcharge ?? prev.holiday_surcharge,
            vehicle_motorbike: data.vehicle_motorbike ?? prev.vehicle_motorbike,
            vehicle_bike: data.vehicle_bike ?? prev.vehicle_bike,
            vehicle_car: data.vehicle_car ?? prev.vehicle_car,
            vehicle_van: data.vehicle_van ?? prev.vehicle_van,
            vehicle_truck: data.vehicle_truck ?? prev.vehicle_truck,
          }));
        }
      })
      .catch((err) => {
        if (active) {
          setErrorMsg(extractApiError(err, 'Lỗi tải cấu hình cước phí'));
        }
      });

    api
      .get('/users/admin/tier-configs')
      .then((res) => {
        if (!active) return;
        const list = Array.isArray(res.data) ? [...res.data] : [];
        list.sort(
          (a, b) =>
            TIER_ORDER.indexOf(String(a.tierName).toUpperCase()) -
            TIER_ORDER.indexOf(String(b.tierName).toUpperCase()),
        );
        setTierConfigs(list);
      })
      .catch((err) => {
        if (active) {
          setErrorMsg(extractApiError(err, 'Lỗi tải cấu hình thăng hạng'));
        }
      })
      .finally(() => {
        if (active) setLoadingTiers(false);
      });

    return () => {
      active = false;
    };
  }, []);

  const handleFieldChange = (key, value) => {
    setSettings((prev) => ({ ...prev, [key]: value }));
  };

  const handleSaveOperation = async () => {
    setErrorMsg('');
    setSuccessMsg('');
    try {
      const payload = Object.fromEntries(
        Object.entries(settings).map(([k, v]) => [k, String(v).trim()]),
      );
      await api.post('/shipments/settings', payload);
      setSuccessMsg('Đã lưu toàn bộ cấu hình cước phí và hệ số phương tiện thành công!');
    } catch (error) {
      setErrorMsg(extractApiError(error, 'Lỗi khi lưu cấu hình vận hành!'));
    }
  };

  const handlePointChange = (index, newValue) => {
    setTierConfigs((prev) =>
      prev.map((item, idx) =>
        idx === index ? { ...item, minPoints: parseInt(newValue, 10) || 0 } : item,
      ),
    );
  };

  const handleSaveTiers = async () => {
    setErrorMsg('');
    setSuccessMsg('');
    try {
      const payload = tierConfigs.map((c) => ({
        tierName: c.tierName,
        minPoints: Number(c.minPoints ?? 0),
      }));
      await api.put('/users/admin/tier-configs/update', payload);
      setSuccessMsg(
        'Đã lưu quy tắc thăng hạng mới và đồng bộ hạng toàn hệ thống thành công!',
      );
    } catch (error) {
      setErrorMsg(extractApiError(error, 'Lỗi khi lưu cấu hình thăng hạng!'));
    }
  };

  return (
    <div style={{ maxWidth: '900px', paddingBottom: '50px', margin: '0 auto' }}>
      <h1 style={{ color: '#2D3748', marginBottom: '10px', display: 'flex', alignItems: 'center', gap: '10px' }}>
        <FaCogs style={{ color: '#1E88E5' }} /> Cài đặt hệ thống lõi
      </h1>
      <p style={{ color: '#718096', marginBottom: '20px' }}>
        Quản lý giá cước, phụ phí, hệ số phương tiện và quy tắc thăng hạng tự động.
      </p>

      {errorMsg && (
        <div role="alert" style={styles.errorAlert}>
          {errorMsg}
        </div>
      )}
      {successMsg && (
        <div role="status" style={styles.successAlert}>
          {successMsg}
        </div>
      )}

      <div style={styles.tabContainer}>
        <button
          style={activeTab === 'operation' ? styles.activeTab : styles.tab}
          onClick={() => setActiveTab('operation')}
        >
          <FaMoneyBillWave /> Cước phí & Vận hành
        </button>
        <button
          style={activeTab === 'tiers' ? styles.activeTab : styles.tab}
          onClick={() => setActiveTab('tiers')}
        >
          <FaTrophy /> Quy tắc Thăng hạng
        </button>
      </div>

      {activeTab === 'operation' && (
        <div>
          <div style={styles.card}>
            <h3 style={styles.cardTitle}>1. Giá cước cơ bản (VNĐ)</h3>
            <div style={styles.grid3}>
              <div>
                <label htmlFor="base_fare" style={styles.label}>
                  Cước mở máy (base_fare)
                </label>
                <input
                  id="base_fare"
                  type="number"
                  style={styles.input}
                  value={settings.base_fare}
                  onChange={(e) => handleFieldChange('base_fare', e.target.value)}
                />
              </div>
              <div>
                <label htmlFor="price_per_km" style={styles.label}>
                  Giá mỗi km (price_per_km)
                </label>
                <input
                  id="price_per_km"
                  type="number"
                  style={styles.input}
                  value={settings.price_per_km}
                  onChange={(e) => handleFieldChange('price_per_km', e.target.value)}
                />
              </div>
              <div>
                <label htmlFor="min_fare" style={styles.label}>
                  Giá tối thiểu (min_fare)
                </label>
                <input
                  id="min_fare"
                  type="number"
                  style={styles.input}
                  value={settings.min_fare}
                  onChange={(e) => handleFieldChange('min_fare', e.target.value)}
                />
              </div>
            </div>
          </div>

          <div style={styles.card}>
            <h3 style={styles.cardTitle}>2. Hệ số phương tiện giao hàng</h3>
            <div style={styles.grid3}>
              <div>
                <label htmlFor="vehicle_motorbike" style={styles.label}>
                  Xe máy (MOTORBIKE)
                </label>
                <input
                  id="vehicle_motorbike"
                  type="number"
                  step="0.1"
                  style={styles.input}
                  value={settings.vehicle_motorbike}
                  onChange={(e) =>
                    handleFieldChange('vehicle_motorbike', e.target.value)
                  }
                />
              </div>
              <div>
                <label htmlFor="vehicle_bike" style={styles.label}>
                  Xe đạp (BIKE)
                </label>
                <input
                  id="vehicle_bike"
                  type="number"
                  step="0.1"
                  style={styles.input}
                  value={settings.vehicle_bike}
                  onChange={(e) => handleFieldChange('vehicle_bike', e.target.value)}
                />
              </div>
              <div>
                <label htmlFor="vehicle_car" style={styles.label}>
                  Ô tô (CAR)
                </label>
                <input
                  id="vehicle_car"
                  type="number"
                  step="0.1"
                  style={styles.input}
                  value={settings.vehicle_car}
                  onChange={(e) => handleFieldChange('vehicle_car', e.target.value)}
                />
              </div>
              <div>
                <label htmlFor="vehicle_van" style={styles.label}>
                  Xe bán tải (VAN)
                </label>
                <input
                  id="vehicle_van"
                  type="number"
                  step="0.1"
                  style={styles.input}
                  value={settings.vehicle_van}
                  onChange={(e) => handleFieldChange('vehicle_van', e.target.value)}
                />
              </div>
              <div>
                <label htmlFor="vehicle_truck" style={styles.label}>
                  Xe tải (TRUCK)
                </label>
                <input
                  id="vehicle_truck"
                  type="number"
                  step="0.1"
                  style={styles.input}
                  value={settings.vehicle_truck}
                  onChange={(e) => handleFieldChange('vehicle_truck', e.target.value)}
                />
              </div>
            </div>
          </div>

          <div style={styles.card}>
            <h3 style={styles.cardTitle}>3. Phụ phí (%) — Áp dụng trên cước tích lũy</h3>
            <div style={styles.grid2}>
              <div>
                <label htmlFor="peak_hour_surcharge" style={styles.label}>
                  Giờ cao điểm (peak_hour_surcharge)
                </label>
                <div style={styles.inputGroup}>
                  <input
                    id="peak_hour_surcharge"
                    type="number"
                    style={styles.input}
                    value={settings.peak_hour_surcharge}
                    onChange={(e) =>
                      handleFieldChange('peak_hour_surcharge', e.target.value)
                    }
                  />
                  <span style={styles.unit}>%</span>
                </div>
              </div>
              <div>
                <label htmlFor="holiday_surcharge" style={styles.label}>
                  Ngày lễ (holiday_surcharge)
                </label>
                <div style={styles.inputGroup}>
                  <input
                    id="holiday_surcharge"
                    type="number"
                    style={styles.input}
                    value={settings.holiday_surcharge}
                    onChange={(e) =>
                      handleFieldChange('holiday_surcharge', e.target.value)
                    }
                  />
                  <span style={styles.unit}>%</span>
                </div>
              </div>
            </div>
          </div>

          <div style={styles.infoNote}>
            <FaInfoCircle color="#3182CE" />
            <span>
              Phụ phí khu vực (Geofencing) được xử lý nội bộ tại <code>location-service</code>.
            </span>
          </div>

          <button onClick={handleSaveOperation} style={styles.saveBtn}>
            <FaSave /> LƯU CẤU HÌNH VẬN HÀNH
          </button>
        </div>
      )}

      {activeTab === 'tiers' && (
        <div>
          <div style={styles.card}>
            <div style={{ display: 'flex', alignItems: 'center', gap: '10px', marginBottom: '20px', color: '#3182CE' }}>
              <FaShieldAlt size={20} />
              <h3 style={{ margin: 0 }}>Cấu hình quy tắc thăng hạng tự động</h3>
            </div>
            <p style={{ color: '#718096', marginBottom: '24px', fontSize: '14px' }}>
              Các mốc điểm phải tăng dần từ BRONZE đến DIAMOND. Hệ thống sẽ tự động tính lại hạng cho toàn bộ người dùng sau khi lưu.
            </p>

            {loadingTiers ? (
              <p style={{ textAlign: 'center', color: '#718096' }}>
                Đang tải cấu hình thăng hạng...
              </p>
            ) : (
              <div style={{ display: 'flex', flexDirection: 'column', gap: '15px' }}>
                {tierConfigs.length > 0 ? (
                  tierConfigs.map((config, index) => (
                    <div key={config.id ?? config.tierName} style={styles.tierRow}>
                      <div style={{ display: 'flex', alignItems: 'center', gap: '15px', width: '200px' }}>
                        <div
                          style={{
                            ...styles.dot,
                            backgroundColor: getTierColor(config.tierName),
                          }}
                        />
                        <span style={{ fontWeight: 'bold', color: '#2D3748' }}>
                          Hạng {config.tierName}
                        </span>
                      </div>

                      <div style={{ display: 'flex', alignItems: 'center', gap: '15px', flex: 1 }}>
                        <FaArrowRight style={{ color: '#CBD5E0' }} />
                        <span>Từ</span>
                        <input
                          type="number"
                          aria-label={`Điểm tối thiểu hạng ${config.tierName}`}
                          value={config.minPoints}
                          onChange={(e) => handlePointChange(index, e.target.value)}
                          style={{
                            ...styles.input,
                            width: '120px',
                            textAlign: 'center',
                            fontWeight: 'bold',
                          }}
                          disabled={config.tierName === 'BRONZE'}
                        />
                        <span style={{ color: '#718096' }}>điểm tích lũy</span>
                      </div>
                    </div>
                  ))
                ) : (
                  <p style={{ textAlign: 'center', color: '#E53E3E' }}>
                    Chưa có dữ liệu cấu hình trong Database!
                  </p>
                )}
              </div>
            )}
          </div>

          <button
            onClick={handleSaveTiers}
            style={styles.saveBtn}
            disabled={tierConfigs.length === 0}
          >
            <FaSave /> LƯU QUY TẮC THĂNG HẠNG
          </button>
        </div>
      )}
    </div>
  );
}

const getTierColor = (tier) => {
  const colors = {
    DIAMOND: '#3182CE',
    PLATINUM: '#475569',
    GOLD: '#D69E2E',
    SILVER: '#718096',
    BRONZE: '#C05621',
  };
  return colors[tier] || '#CBD5E0';
};

const styles = {
  errorAlert: {
    backgroundColor: '#FFF5F5',
    border: '1px solid #FEB2B2',
    color: '#C53030',
    padding: '12px 16px',
    borderRadius: '8px',
    marginBottom: '16px',
  },
  successAlert: {
    backgroundColor: '#F0FFF4',
    border: '1px solid #9AE6B4',
    color: '#276749',
    padding: '12px 16px',
    borderRadius: '8px',
    marginBottom: '16px',
  },
  tabContainer: { display: 'flex', gap: '10px', marginBottom: '25px', borderBottom: '2px solid #E2E8F0' },
  tab: { padding: '12px 20px', border: 'none', backgroundColor: 'transparent', color: '#718096', fontWeight: 'bold', fontSize: '15px', cursor: 'pointer', display: 'flex', alignItems: 'center', gap: '8px' },
  activeTab: { padding: '12px 20px', border: 'none', backgroundColor: 'transparent', color: '#1E88E5', fontWeight: 'bold', fontSize: '15px', cursor: 'pointer', display: 'flex', alignItems: 'center', gap: '8px', borderBottom: '3px solid #1E88E5' },
  card: { backgroundColor: 'white', padding: '25px', borderRadius: '12px', boxShadow: '0 2px 10px rgba(0,0,0,0.05)', marginBottom: '25px', border: '1px solid #E2E8F0' },
  cardTitle: { margin: '0 0 20px 0', fontSize: '16px', color: '#2D3748', borderBottom: '2px solid #EBF8FF', paddingBottom: '10px' },
  grid3: { display: 'grid', gridTemplateColumns: 'repeat(3, 1fr)', gap: '20px' },
  grid2: { display: 'grid', gridTemplateColumns: 'repeat(2, 1fr)', gap: '20px' },
  label: { display: 'block', fontSize: '13px', fontWeight: 'bold', color: '#4A5568', marginBottom: '8px' },
  input: { width: '100%', padding: '10px', borderRadius: '6px', border: '1px solid #CBD5E0', outline: 'none', boxSizing: 'border-box' },
  inputGroup: { display: 'flex', alignItems: 'center', gap: '10px', flex: 1 },
  unit: { fontWeight: 'bold', color: '#4A5568' },
  infoNote: { display: 'flex', alignItems: 'center', gap: '10px', backgroundColor: '#EBF8FF', color: '#2B6CB0', padding: '12px 16px', borderRadius: '8px', marginBottom: '20px', fontSize: '13px' },
  saveBtn: { display: 'flex', alignItems: 'center', justifyContent: 'center', gap: '10px', backgroundColor: '#1E88E5', color: 'white', padding: '15px 30px', border: 'none', borderRadius: '8px', fontSize: '16px', fontWeight: 'bold', cursor: 'pointer', width: '100%' },
  tierRow: { display: 'flex', alignItems: 'center', padding: '15px', backgroundColor: '#F7FAFC', border: '1px solid #E2E8F0', borderRadius: '8px' },
  dot: { width: '12px', height: '12px', borderRadius: '50%' },
};
