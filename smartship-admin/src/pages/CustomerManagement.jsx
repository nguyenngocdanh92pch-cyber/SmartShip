import { useState, useEffect, useCallback } from 'react';
import {
  FaCrown,
  FaSearch,
  FaEye,
  FaTimes,
  FaBan,
  FaCheck,
  FaHistory,
  FaStar,
  FaBox,
  FaMedal,
} from 'react-icons/fa';
import api, { unwrapPage, extractApiError } from '../services/api';

const PAGE_SIZE = 20;

export default function CustomerManagement() {
  const [searchTerm, setSearchTerm] = useState('');
  const [filterTier, setFilterTier] = useState('ALL');
  const [selectedCustomer, setSelectedCustomer] = useState(null);
  const [customers, setCustomers] = useState([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(1);
  const [loading, setLoading] = useState(true);
  const [errorMsg, setErrorMsg] = useState('');

  const fetchCustomers = useCallback(async (pageIndex = 0) => {
    setLoading(true);
    setErrorMsg('');
    try {
      const customerRes = await api.get('/users/customers', {
        params: { page: pageIndex, size: PAGE_SIZE },
      });
      const paged = unwrapPage(customerRes.data);
      const mappedCustomers = paged.content.map((user) => ({
        rawId: user.userId,
        id: `KH-${user.userId}`,
        name: user.fullName || 'Khách hàng mới',
        phone: user.phone || 'Chưa cập nhật',
        defaultAddress: user.defaultAddress || 'Chưa cập nhật',
        totalOrders: user.totalOrders || 0,
        tier: user.tier || 'BRONZE',
        points: user.rewardPoints || 0,
        status: String(user.status || 'ACTIVE').toUpperCase(),
        history: [],
      }));
      setCustomers(mappedCustomers);
      setTotalPages(Math.max(paged.totalPages, 1));
    } catch (error) {
      setErrorMsg(extractApiError(error, 'Lỗi khi tải danh sách khách hàng'));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    fetchCustomers(page);
  }, [fetchCustomers, page]);

  const handleViewDetails = async (customer) => {
    setSelectedCustomer({ ...customer, history: [] });
    try {
      const res = await api.get(`/shipments/sender/${customer.rawId}`);
      const list = Array.isArray(res.data) ? res.data : [];
      const realHistory = list.map((order) => ({
        id: `SH-${order.id}`,
        date: order.createdAt
          ? new Date(order.createdAt).toLocaleString('vi-VN')
          : 'Gần đây',
        fee: Number(order.shippingCost || 0),
        status: order.status,
      }));
      setSelectedCustomer((prev) => (prev ? { ...prev, history: realHistory } : null));
    } catch {
      setSelectedCustomer((prev) => (prev ? { ...prev, history: [] } : null));
    }
  };

  const filteredCustomers = customers.filter((c) => {
    const matchTier = filterTier === 'ALL' || c.tier === filterTier;
    const keyword = searchTerm.toLowerCase();
    const matchSearch =
      (c.name || '').toLowerCase().includes(keyword) ||
      (c.phone || '').includes(keyword) ||
      (c.id || '').toLowerCase().includes(keyword);
    return matchTier && matchSearch;
  });

  const handleToggleLock = async (customer) => {
    const isLocked = customer.status === 'LOCKED';
    const action = isLocked ? 'MỞ KHÓA' : 'KHÓA';
    const endpoint = isLocked
      ? `/users/admin/drivers/${customer.rawId}/approve`
      : `/users/admin/drivers/${customer.rawId}/lock`;
    const nextStatus = isLocked ? 'ACTIVE' : 'LOCKED';

    if (
      window.confirm(
        `Bạn có chắc muốn ${action} tài khoản của khách hàng ${customer.name}?`,
      )
    ) {
      try {
        await api.put(endpoint);
        setCustomers((prev) =>
          prev.map((c) =>
            c.rawId === customer.rawId ? { ...c, status: nextStatus } : c,
          ),
        );
        setSelectedCustomer((prev) =>
          prev && prev.rawId === customer.rawId
            ? { ...prev, status: nextStatus }
            : prev,
        );
      } catch (error) {
        alert(extractApiError(error, 'Lỗi khi cập nhật trạng thái tài khoản!'));
      }
    }
  };

  const getTierBadge = (tier) => {
    switch (tier) {
      case 'DIAMOND':
        return (
          <span style={styles.badgeDiamond}>
            <FaCrown style={{ marginRight: '3px' }} /> KIM CƯƠNG
          </span>
        );
      case 'PLATINUM':
        return (
          <span style={styles.badgePlatinum}>
            <FaStar style={{ marginRight: '3px' }} /> BẠCH KIM
          </span>
        );
      case 'GOLD':
        return (
          <span style={styles.badgeGold}>
            <FaMedal style={{ marginRight: '3px' }} /> VÀNG
          </span>
        );
      case 'SILVER':
        return (
          <span style={styles.badgeSilver}>
            <FaMedal style={{ marginRight: '3px' }} /> BẠC
          </span>
        );
      default:
        return (
          <span style={styles.badgeBronze}>
            <FaMedal style={{ marginRight: '3px' }} /> ĐỒNG
          </span>
        );
    }
  };

  return (
    <div style={{ paddingBottom: '50px' }}>
      <h1
        style={{
          color: '#2D3748',
          marginBottom: '25px',
          display: 'flex',
          alignItems: 'center',
          gap: '10px',
        }}
      >
        <FaCrown style={{ color: '#F6E05E' }} /> Quản lý Khách hàng (Người gửi)
      </h1>

      {errorMsg && (
        <div role="alert" style={styles.errorAlert}>
          {errorMsg}
        </div>
      )}

      <div style={{ display: 'flex', gap: '15px', marginBottom: '20px' }}>
        <div
          style={{
            display: 'flex',
            alignItems: 'center',
            backgroundColor: 'white',
            padding: '10px 15px',
            borderRadius: '8px',
            border: '1px solid #E2E8F0',
            flex: 1,
          }}
        >
          <FaSearch style={{ color: '#A0AEC0', marginRight: '10px' }} />
          <input
            type="text"
            placeholder="Tìm theo Mã KH, Tên, SĐT..."
            style={{ border: 'none', outline: 'none', width: '100%' }}
            value={searchTerm}
            onChange={(e) => setSearchTerm(e.target.value)}
          />
        </div>

        <select
          style={styles.selectInput}
          value={filterTier}
          onChange={(e) => setFilterTier(e.target.value)}
        >
          <option value="ALL">Tất cả Hạng thành viên</option>
          <option value="DIAMOND">Hạng Kim Cương</option>
          <option value="PLATINUM">Hạng Bạch Kim</option>
          <option value="GOLD">Hạng Vàng</option>
          <option value="SILVER">Hạng Bạc</option>
          <option value="BRONZE">Hạng Đồng</option>
        </select>
      </div>

      <div
        style={{
          backgroundColor: 'white',
          borderRadius: '12px',
          boxShadow: '0 4px 6px rgba(0,0,0,0.05)',
          overflow: 'hidden',
        }}
      >
        <table style={{ width: '100%', borderCollapse: 'collapse' }}>
          <thead>
            <tr>
              <th style={styles.th}>Mã KH</th>
              <th style={styles.th}>Khách hàng</th>
              <th style={styles.th}>Tổng đơn</th>
              <th style={styles.th}>Điểm thưởng</th>
              <th style={styles.th}>Hạng thành viên</th>
              <th style={styles.th}>Trạng thái</th>
              <th style={styles.th}>Thao tác</th>
            </tr>
          </thead>
          <tbody>
            {loading ? (
              <tr>
                <td colSpan="7" style={{ textAlign: 'center', padding: '30px', color: '#718096' }}>
                  Đang tải danh sách khách hàng...
                </td>
              </tr>
            ) : filteredCustomers.length > 0 ? (
              filteredCustomers.map((c) => (
                <tr key={c.id} style={styles.tr}>
                  <td style={styles.td}>
                    <strong>{c.id}</strong>
                  </td>
                  <td style={styles.td}>
                    <div>
                      <strong>{c.name}</strong>
                    </div>
                    <div style={{ fontSize: '12px', color: '#718096' }}>{c.phone}</div>
                  </td>
                  <td style={styles.td}>
                    <strong>{c.totalOrders}</strong> đơn
                  </td>
                  <td style={styles.td}>
                    <span style={{ color: '#DD6B20', fontWeight: 'bold' }}>
                      {c.points.toLocaleString('vi-VN')}
                    </span>
                  </td>
                  <td style={styles.td}>{getTierBadge(c.tier)}</td>
                  <td style={styles.td}>
                    {c.status === 'ACTIVE' ? (
                      <span style={{ color: '#38A169', fontWeight: 'bold', fontSize: '13px' }}>
                        Đang hoạt động
                      </span>
                    ) : (
                      <span style={{ color: '#E53E3E', fontWeight: 'bold', fontSize: '13px' }}>
                        Bị khóa
                      </span>
                    )}
                  </td>
                  <td style={styles.td}>
                    <button onClick={() => handleViewDetails(c)} style={styles.iconBtn}>
                      <FaEye /> Chi tiết
                    </button>
                  </td>
                </tr>
              ))
            ) : (
              <tr>
                <td colSpan="7" style={{ textAlign: 'center', padding: '30px', color: '#718096' }}>
                  Không tìm thấy khách hàng nào.
                </td>
              </tr>
            )}
          </tbody>
        </table>
      </div>

      <div style={styles.paginationBar}>
        <button
          type="button"
          disabled={page <= 0}
          onClick={() => setPage((p) => Math.max(p - 1, 0))}
          style={styles.pageBtn}
        >
          Trang trước
        </button>
        <span style={{ fontSize: '14px', color: '#4A5568' }}>
          Trang {page + 1} / {totalPages}
        </span>
        <button
          type="button"
          disabled={page + 1 >= totalPages}
          onClick={() => setPage((p) => p + 1)}
          style={styles.pageBtn}
        >
          Trang sau
        </button>
      </div>

      {selectedCustomer && (
        <div style={styles.modalOverlay}>
          <div style={styles.modalContent}>
            <div
              style={{
                display: 'flex',
                justifyContent: 'space-between',
                alignItems: 'center',
                borderBottom: '1px solid #E2E8F0',
                paddingBottom: '15px',
                marginBottom: '20px',
              }}
            >
              <h2 style={{ margin: 0, color: '#2D3748', display: 'flex', alignItems: 'center', gap: '10px' }}>
                Hồ sơ: <span style={{ color: '#1E88E5' }}>{selectedCustomer.id}</span>
              </h2>
              <button
                onClick={() => setSelectedCustomer(null)}
                style={{ background: 'none', border: 'none', cursor: 'pointer', color: '#A0AEC0' }}
              >
                <FaTimes size={24} />
              </button>
            </div>

            <div style={{ display: 'flex', gap: '30px' }}>
              <div style={{ flex: 1 }}>
                <div style={{ display: 'flex', alignItems: 'center', gap: '15px', marginBottom: '20px' }}>
                  <div
                    style={{
                      width: '60px',
                      height: '60px',
                      borderRadius: '50%',
                      backgroundColor: '#EBF8FF',
                      color: '#3182CE',
                      display: 'flex',
                      justifyContent: 'center',
                      alignItems: 'center',
                      fontSize: '24px',
                      fontWeight: 'bold',
                    }}
                  >
                    {selectedCustomer.name.charAt(0)}
                  </div>
                  <div>
                    <h3 style={{ margin: '0 0 5px 0', color: '#2D3748' }}>{selectedCustomer.name}</h3>
                    <p style={{ margin: 0, color: '#718096', fontSize: '14px' }}>{selectedCustomer.phone}</p>
                  </div>
                </div>

                <div style={{ backgroundColor: '#F7FAFC', padding: '15px', borderRadius: '8px', border: '1px solid #E2E8F0' }}>
                  <div style={{ display: 'flex', justifyContent: 'space-between', marginBottom: '10px', fontSize: '14px' }}>
                    <span>Địa chỉ mặc định:</span> <strong>{selectedCustomer.defaultAddress}</strong>
                  </div>
                  <div style={{ display: 'flex', justifyContent: 'space-between', marginBottom: '10px', fontSize: '14px' }}>
                    <span>Hạng thành viên:</span> {getTierBadge(selectedCustomer.tier)}
                  </div>
                  <div style={{ display: 'flex', justifyContent: 'space-between', marginBottom: '10px', fontSize: '14px' }}>
                    <span>Tổng đơn:</span> <strong>{selectedCustomer.totalOrders} đơn</strong>
                  </div>
                  <div style={{ display: 'flex', justifyContent: 'space-between', fontSize: '14px' }}>
                    <span>Điểm:</span>{' '}
                    <strong style={{ color: '#DD6B20' }}>
                      {selectedCustomer.points.toLocaleString('vi-VN')} pt
                    </strong>
                  </div>
                </div>
              </div>

              <div style={{ flex: 1.5 }}>
                <h4 style={{ margin: '0 0 15px 0', color: '#4A5568', display: 'flex', alignItems: 'center', gap: '8px' }}>
                  <FaHistory /> Lịch sử đơn hàng gần đây
                </h4>

                {selectedCustomer.history && selectedCustomer.history.length > 0 ? (
                  <div style={{ border: '1px solid #E2E8F0', borderRadius: '8px', overflow: 'hidden', maxHeight: '220px', overflowY: 'auto' }}>
                    <table style={{ width: '100%', borderCollapse: 'collapse', fontSize: '13px' }}>
                      <thead style={{ backgroundColor: '#F7FAFC', position: 'sticky', top: 0 }}>
                        <tr>
                          <th style={{ padding: '10px', textAlign: 'left', color: '#718096' }}>Mã đơn</th>
                          <th style={{ padding: '10px', textAlign: 'left', color: '#718096' }}>Ngày</th>
                          <th style={{ padding: '10px', textAlign: 'left', color: '#718096' }}>Cước phí</th>
                          <th style={{ padding: '10px', textAlign: 'left', color: '#718096' }}>Trạng thái</th>
                        </tr>
                      </thead>
                      <tbody>
                        {selectedCustomer.history.map((order, idx) => (
                          <tr key={idx} style={{ borderTop: '1px solid #E2E8F0' }}>
                            <td style={{ padding: '10px' }}>
                              <strong>{order.id}</strong>
                            </td>
                            <td style={{ padding: '10px' }}>{order.date}</td>
                            <td style={{ padding: '10px' }}>{order.fee.toLocaleString('vi-VN')}đ</td>
                            <td style={{ padding: '10px' }}>
                              {order.status === 'DELIVERED' ? (
                                <span style={{ color: '#38A169' }}>Hoàn thành</span>
                              ) : order.status === 'CANCELLED' ? (
                                <span style={{ color: '#E53E3E' }}>Đã hủy</span>
                              ) : (
                                <span style={{ color: '#3182CE' }}>{order.status}</span>
                              )}
                            </td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                ) : (
                  <div style={{ padding: '20px', textAlign: 'center', backgroundColor: '#F7FAFC', borderRadius: '8px', color: '#A0AEC0', fontSize: '14px' }}>
                    <FaBox size={24} style={{ marginBottom: '10px', color: '#CBD5E0' }} />
                    <br />
                    Khách hàng này chưa có đơn hàng nào.
                  </div>
                )}
              </div>
            </div>

            <div style={{ display: 'flex', justifyContent: 'flex-end', gap: '15px', borderTop: '1px solid #E2E8F0', paddingTop: '20px', marginTop: '20px' }}>
              {selectedCustomer.status === 'ACTIVE' ? (
                <button onClick={() => handleToggleLock(selectedCustomer)} style={styles.dangerBtn}>
                  <FaBan /> Khóa tài khoản
                </button>
              ) : (
                <button onClick={() => handleToggleLock(selectedCustomer)} style={styles.successBtn}>
                  <FaCheck /> Mở khóa tài khoản
                </button>
              )}
              <button onClick={() => setSelectedCustomer(null)} style={styles.primaryBtn}>
                Đóng
              </button>
            </div>
          </div>
        </div>
      )}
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
  th: { textAlign: 'left', padding: '15px', backgroundColor: '#F7FAFC', color: '#4A5568', borderBottom: '2px solid #E2E8F0' },
  td: { padding: '15px', color: '#2D3748', borderBottom: '1px solid #E2E8F0' },
  tr: { transition: '0.2s' },
  selectInput: { padding: '10px', borderRadius: '8px', border: '1px solid #E2E8F0', outline: 'none', color: '#4A5568', backgroundColor: 'white' },
  iconBtn: { backgroundColor: 'transparent', color: '#1E88E5', border: 'none', cursor: 'pointer', fontWeight: 'bold', display: 'flex', alignItems: 'center', gap: '5px' },
  paginationBar: { display: 'flex', justifyContent: 'flex-end', alignItems: 'center', gap: '12px', marginTop: '16px' },
  pageBtn: { padding: '8px 14px', borderRadius: '6px', border: '1px solid #CBD5E0', backgroundColor: 'white', cursor: 'pointer' },
  badgeDiamond: { backgroundColor: '#EBF8FF', color: '#3182CE', padding: '5px 10px', borderRadius: '20px', fontSize: '12px', fontWeight: 'bold', border: '1px solid #3182CE', display: 'inline-flex', alignItems: 'center' },
  badgePlatinum: { backgroundColor: '#F1F5F9', color: '#475569', padding: '5px 10px', borderRadius: '20px', fontSize: '12px', fontWeight: 'bold', border: '1px solid #94A3B8', display: 'inline-flex', alignItems: 'center' },
  badgeGold: { backgroundColor: '#FEFCBF', color: '#B7791F', padding: '5px 10px', borderRadius: '20px', fontSize: '12px', fontWeight: 'bold', border: '1px solid #B7791F', display: 'inline-flex', alignItems: 'center' },
  badgeSilver: { backgroundColor: '#EDF2F7', color: '#718096', padding: '5px 10px', borderRadius: '20px', fontSize: '12px', fontWeight: 'bold', border: '1px solid #CBD5E0', display: 'inline-flex', alignItems: 'center' },
  badgeBronze: { backgroundColor: '#FFFAF0', color: '#C05621', padding: '5px 10px', borderRadius: '20px', fontSize: '12px', fontWeight: 'bold', border: '1px solid #DD6B20', display: 'inline-flex', alignItems: 'center' },
  modalOverlay: { position: 'fixed', top: 0, left: 0, width: '100vw', height: '100vh', backgroundColor: 'rgba(0,0,0,0.5)', display: 'flex', justifyContent: 'center', alignItems: 'center', zIndex: 1000 },
  modalContent: { backgroundColor: 'white', padding: '30px', borderRadius: '15px', width: '800px', maxWidth: '95%', boxShadow: '0 10px 25px rgba(0,0,0,0.2)' },
  primaryBtn: { backgroundColor: '#E2E8F0', color: '#4A5568', border: 'none', padding: '10px 20px', borderRadius: '8px', cursor: 'pointer', fontWeight: 'bold' },
  dangerBtn: { backgroundColor: '#FFF5F5', color: '#E53E3E', border: '1px solid #FC8181', padding: '10px 20px', borderRadius: '8px', cursor: 'pointer', fontWeight: 'bold', display: 'flex', alignItems: 'center', gap: '5px' },
  successBtn: { backgroundColor: '#C6F6D5', color: '#22543D', border: '1px solid #68D391', padding: '10px 20px', borderRadius: '8px', cursor: 'pointer', fontWeight: 'bold', display: 'flex', alignItems: 'center', gap: '5px' },
};
