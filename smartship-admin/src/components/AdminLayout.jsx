import { Outlet, Link, useLocation, useNavigate } from 'react-router-dom';
import {
  FaChartLine,
  FaBox,
  FaBullhorn,
  FaMapMarkedAlt,
  FaCogs,
  FaChartBar,
  FaUserFriends,
  FaMotorcycle,
  FaRobot,
  FaSignOutAlt,
} from 'react-icons/fa';
import { useAuth } from '../context/AuthContext';

export default function AdminLayout() {
  const location = useLocation();
  const navigate = useNavigate();
  const { user, logout } = useAuth();

  const activeStyle = {
    backgroundColor: '#EBF8FF',
    color: '#1E88E5',
    borderRadius: '8px',
  };
  const getLinkStyle = (path) => ({
    ...navItem,
    ...(location.pathname === path ? activeStyle : {}),
  });

  const handleLogout = async () => {
    await logout();
    navigate('/login', { replace: true });
  };

  return (
    <div style={{ display: 'flex', height: '100vh', backgroundColor: '#F7FAFC' }}>
      <div
        style={{
          width: '260px',
          backgroundColor: 'white',
          borderRight: '1px solid #E2E8F0',
          padding: '20px',
          display: 'flex',
          flexDirection: 'column',
        }}
      >
        <h2 style={{ color: '#1E88E5', textAlign: 'center', marginBottom: '24px' }}>
          SMARTSHIP
        </h2>

        <nav
          style={{
            display: 'flex',
            flexDirection: 'column',
            gap: '5px',
            overflowY: 'auto',
            paddingRight: '5px',
            flex: 1,
          }}
        >
          <p style={menuGroupTitle}>Quản lý Đối tác & Đơn</p>
          <Link to="/" style={getLinkStyle('/')}>
            <FaChartLine /> Tổng quan
          </Link>
          <Link to="/customers" style={getLinkStyle('/customers')}>
            <FaUserFriends /> Khách hàng
          </Link>
          <Link to="/drivers" style={getLinkStyle('/drivers')}>
            <FaMotorcycle /> Tài xế
          </Link>
          <Link to="/shipments" style={getLinkStyle('/shipments')}>
            <FaBox /> Đơn hàng
          </Link>
          <Link to="/promotions" style={getLinkStyle('/promotions')}>
            <FaBullhorn /> Khuyến mãi (FCM)
          </Link>

          <p style={menuGroupTitle}>Vận hành & Hệ thống</p>
          <Link to="/live" style={getLinkStyle('/live')}>
            <FaMapMarkedAlt /> Giám sát Live
          </Link>
          <Link to="/analytics" style={getLinkStyle('/analytics')}>
            <FaChartBar /> Báo cáo doanh thu
          </Link>
          <Link to="/chatbot-knowledge" style={getLinkStyle('/chatbot-knowledge')}>
            <FaRobot /> Quản lý AI Chatbot
          </Link>
          <Link to="/settings" style={getLinkStyle('/settings')}>
            <FaCogs /> Cài đặt hệ thống
          </Link>
        </nav>

        <div style={footerBox}>
          <div style={{ marginBottom: '10px', fontSize: '13px', color: '#4A5568' }}>
            <strong>{user?.fullName || 'Admin'}</strong>
            <div style={{ fontSize: '12px', color: '#718096' }}>
              {user?.phoneNumber || ''}
            </div>
          </div>
          <button type="button" onClick={handleLogout} style={logoutBtn}>
            <FaSignOutAlt /> Đăng xuất
          </button>
        </div>
      </div>
      <div style={{ flex: 1, padding: '40px', overflowY: 'auto' }}>
        <Outlet />
      </div>
    </div>
  );
}

const navItem = {
  display: 'flex',
  alignItems: 'center',
  gap: '12px',
  padding: '12px 15px',
  textDecoration: 'none',
  color: '#4A5568',
  fontWeight: '600',
  transition: '0.3s',
};
const menuGroupTitle = {
  fontSize: '12px',
  fontWeight: 'bold',
  color: '#A0AEC0',
  textTransform: 'uppercase',
  marginTop: '15px',
  marginBottom: '5px',
  paddingLeft: '10px',
};
const footerBox = {
  borderTop: '1px solid #E2E8F0',
  paddingTop: '14px',
  marginTop: '12px',
};
const logoutBtn = {
  width: '100%',
  display: 'flex',
  alignItems: 'center',
  justifyContent: 'center',
  gap: '8px',
  padding: '10px 12px',
  backgroundColor: '#FFF5F5',
  color: '#C53030',
  border: '1px solid #FEB2B2',
  borderRadius: '8px',
  cursor: 'pointer',
  fontWeight: '600',
};
