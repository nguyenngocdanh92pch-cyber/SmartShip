import { useState, useEffect } from 'react';
import {
  FaBoxOpen,
  FaCheckCircle,
  FaArrowUp,
  FaArrowDown,
  FaClock,
} from 'react-icons/fa';
import {
  BarChart,
  Bar,
  XAxis,
  YAxis,
  CartesianGrid,
  Tooltip,
  ResponsiveContainer,
} from 'recharts';
import api, { extractApiError } from '../services/api';

export default function Dashboard() {
  const [stats, setStats] = useState({
    doanhThu: 0,
    tongDonHang: 0,
    taiXeHoatDong: 0,
    tongKhachHang: 0,
    revTrend: 0,
    orderTrend: 0,
  });
  const [todayOrdersData, setTodayOrdersData] = useState([]);
  const [recentActivities, setRecentActivities] = useState([]);
  const [isLoading, setIsLoading] = useState(true);
  const [errorMsg, setErrorMsg] = useState('');

  useEffect(() => {
    let active = true;
    const fetchFullData = async () => {
      setIsLoading(true);
      setErrorMsg('');
      try {
        const [userRes, shipmentRes] = await Promise.all([
          api.get('/users/dashboard-stats'),
          api.get('/shipments/admin/dashboard-stats'),
        ]);
        if (!active) return;

        const u = userRes.data || {};
        const s = shipmentRes.data || {};

        setStats({
          doanhThu: Number(s.revenueToday ?? 0),
          tongDonHang: Number(s.ordersToday ?? 0),
          taiXeHoatDong: Number(u.activeDrivers ?? 0),
          tongKhachHang: Number(u.totalCustomers ?? 0),
          revTrend: Number(s.revenueGrowth ?? 0),
          orderTrend: Number(s.orderGrowth ?? 0),
        });

        const hourly = Array.isArray(s.hourlyChart)
          ? s.hourlyChart.map((row) => ({
              time: `${row.hour ?? 0}:00`,
              orders: Number(row.count ?? row.orders ?? 0),
            }))
          : [];
        setTodayOrdersData(hourly);

        const activities = Array.isArray(s.recentActivities)
          ? s.recentActivities.map((act) => ({
              id: act.id,
              text: act.message || act.text || '',
              time: act.time
                ? new Date(act.time).toLocaleString('vi-VN')
                : '',
            }))
          : [];
        setRecentActivities(activities);
      } catch (error) {
        if (active) {
          setErrorMsg(extractApiError(error, 'Không thể tải dữ liệu tổng quan'));
        }
      } finally {
        if (active) setIsLoading(false);
      }
    };
    fetchFullData();
    return () => {
      active = false;
    };
  }, []);

  const renderTrend = (value) => (
    <div style={value >= 0 ? styles.kpiTrendPositive : styles.kpiTrendNegative}>
      {value >= 0 ? <FaArrowUp /> : <FaArrowDown />} {Math.abs(value)}% so với hôm qua
    </div>
  );

  return (
    <div style={{ paddingBottom: '50px' }}>
      <h1>
        <FaBoxOpen color="#1E88E5" /> Tổng quan Hệ thống
      </h1>
      <p>
        {isLoading
          ? 'Đang cập nhật dữ liệu thực...'
          : 'Dữ liệu thời gian thực từ Database'}
      </p>

      {errorMsg && (
        <div role="alert" style={styles.errorAlert}>
          {errorMsg}
        </div>
      )}

      <div style={styles.kpiGrid}>
        <div style={styles.kpiCard}>
          <p style={styles.kpiLabel}>DOANH THU HÔM NAY</p>
          <h2 style={styles.kpiValue}>{stats.doanhThu.toLocaleString('vi-VN')}đ</h2>
          {renderTrend(stats.revTrend)}
        </div>

        <div style={styles.kpiCard}>
          <p style={styles.kpiLabel}>TỔNG ĐƠN HÀNG HÔM NAY</p>
          <h2 style={styles.kpiValue}>{stats.tongDonHang}</h2>
          {renderTrend(stats.orderTrend)}
        </div>

        <div style={styles.kpiCard}>
          <p style={styles.kpiLabel}>TÀI XẾ HOẠT ĐỘNG</p>
          <h2 style={styles.kpiValue}>{stats.taiXeHoatDong}</h2>
          <div style={styles.kpiTrendPositive}>
            <FaCheckCircle /> Hệ thống ổn định
          </div>
        </div>

        <div style={styles.kpiCard}>
          <p style={styles.kpiLabel}>TỔNG KHÁCH HÀNG</p>
          <h2 style={styles.kpiValue}>{stats.tongKhachHang}</h2>
          <div style={styles.kpiTrendPositive}>
            <FaCheckCircle /> Người gửi đã đăng ký
          </div>
        </div>
      </div>

      <div style={{ display: 'flex', gap: '20px' }}>
        <div style={styles.chartContainer}>
          <h3>Nhịp độ đặt hàng hôm nay</h3>
          <ResponsiveContainer width="100%" height={300}>
            <BarChart data={todayOrdersData}>
              <CartesianGrid strokeDasharray="3 3" vertical={false} />
              <XAxis dataKey="time" />
              <YAxis />
              <Tooltip cursor={{ fill: '#F7FAFC' }} />
              <Bar dataKey="orders" fill="#1E88E5" radius={[4, 4, 0, 0]} barSize={40} />
            </BarChart>
          </ResponsiveContainer>
        </div>

        <div style={styles.activityContainer}>
          <h3>
            <FaClock /> Hoạt động gần đây
          </h3>
          {recentActivities.length === 0 ? (
            <p style={{ color: '#718096', fontSize: '14px' }}>
              Chưa có hoạt động gần đây.
            </p>
          ) : (
            recentActivities.map((act, index) => (
              <div key={act.id ?? index} style={styles.activityItem}>
                <FaCheckCircle color="#38A169" />
                <div>
                  <p style={{ margin: '0 0 4px 0' }}>{act.text}</p>
                  <span style={{ fontSize: '12px', color: '#718096' }}>{act.time}</span>
                </div>
              </div>
            ))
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
  kpiGrid: {
    display: 'grid',
    gridTemplateColumns: 'repeat(4, 1fr)',
    gap: '20px',
    marginBottom: '25px',
  },
  kpiCard: {
    backgroundColor: 'white',
    padding: '20px',
    borderRadius: '12px',
    border: '1px solid #E2E8F0',
  },
  kpiLabel: { color: '#A0AEC0', fontSize: '11px', fontWeight: 'bold' },
  kpiValue: { fontSize: '24px', margin: '10px 0' },
  kpiTrendPositive: {
    color: '#38A169',
    fontSize: '13px',
    display: 'flex',
    alignItems: 'center',
    gap: '5px',
  },
  kpiTrendNegative: {
    color: '#E53E3E',
    fontSize: '13px',
    display: 'flex',
    alignItems: 'center',
    gap: '5px',
  },
  chartContainer: {
    flex: 2,
    backgroundColor: 'white',
    padding: '20px',
    borderRadius: '12px',
    border: '1px solid #E2E8F0',
  },
  activityContainer: {
    flex: 1,
    backgroundColor: 'white',
    padding: '20px',
    borderRadius: '12px',
    border: '1px solid #E2E8F0',
  },
  activityItem: {
    display: 'flex',
    gap: '10px',
    padding: '10px 0',
    borderBottom: '1px dashed #E2E8F0',
  },
};
