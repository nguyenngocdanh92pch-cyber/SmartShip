import { useState, useEffect, useCallback } from 'react';
import {
  FaSearch,
  FaMotorcycle,
  FaIdCard,
  FaLock,
  FaUnlock,
  FaTimes,
  FaCheck,
} from 'react-icons/fa';
import api, { unwrapPage, extractApiError } from '../services/api';

const PAGE_SIZE = 20;
const PLACEHOLDER_DOC =
  'https://placehold.co/400x250/E2E8F0/A0AEC0?text=Chua+Co+Anh';

function parseVehicleInfo(raw) {
  if (!raw) {
    return { make: 'Đang cập nhật', plate: 'Chưa cập nhật' };
  }
  if (typeof raw === 'object') {
    return {
      make: raw.make || raw.brand || 'Đang cập nhật',
      plate: raw.plate || raw.plateNumber || 'Chưa cập nhật',
    };
  }
  try {
    const parsed = JSON.parse(raw);
    return {
      make: parsed.make || parsed.brand || 'Đang cập nhật',
      plate: parsed.plate || parsed.plateNumber || 'Chưa cập nhật',
    };
  } catch {
    return { make: String(raw), plate: 'Chưa cập nhật' };
  }
}

export default function DriverManagement() {
  const [searchTerm, setSearchTerm] = useState('');
  const [filterStatus, setFilterStatus] = useState('ALL');
  const [reviewProfile, setReviewProfile] = useState(null);
  const [zoomedImage, setZoomedImage] = useState(null);
  const [drivers, setDrivers] = useState([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(1);
  const [loading, setLoading] = useState(true);
  const [errorMsg, setErrorMsg] = useState('');

  const fetchDrivers = useCallback(async (pageIndex = 0) => {
    setLoading(true);
    setErrorMsg('');
    try {
      const driverRes = await api.get('/users/drivers', {
        params: { page: pageIndex, size: PAGE_SIZE },
      });
      const paged = unwrapPage(driverRes.data);

      const mappedDrivers = paged.content.map((d) => {
        const rawId = d.userId ?? d.id;
        const vehicle = parseVehicleInfo(d.vehicleInfo);
        return {
          id: `TX-${rawId}`,
          rawId,
          name: d.fullName || 'Tài xế mới',
          phone: d.phone || 'Chưa cập nhật',
          address: d.defaultAddress || 'Chưa cập nhật',
          totalOrders: d.totalOrders || 0,
          rewardPoints: d.rewardPoints || 0,
          status: String(d.status || 'PENDING').toUpperCase(),
          profile: {
            id_card_image_url: d.idCardImageUrl || PLACEHOLDER_DOC,
            id_card_back_url: d.idCardBackUrl || PLACEHOLDER_DOC,
            driver_license_url: d.driverLicenseUrl || PLACEHOLDER_DOC,
            vehicle_reg_url: d.vehicleRegUrl || PLACEHOLDER_DOC,
            vehicle_info: vehicle,
          },
        };
      });

      setDrivers(mappedDrivers);
      setTotalPages(Math.max(paged.totalPages, 1));
    } catch (error) {
      setErrorMsg(extractApiError(error, 'Lỗi khi tải danh sách tài xế'));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    fetchDrivers(page);
  }, [fetchDrivers, page]);

  const filteredDrivers = drivers.filter((driver) => {
    const matchStatus = filterStatus === 'ALL' || driver.status === filterStatus;
    const keyword = searchTerm.toLowerCase();
    const matchSearch =
      driver.name.toLowerCase().includes(keyword) ||
      driver.phone.includes(keyword) ||
      driver.id.toLowerCase().includes(keyword);
    return matchStatus && matchSearch;
  });

  const handleApproveDriver = async (driver) => {
    if (!window.confirm(`Phê duyệt và kích hoạt đối tác tài xế ${driver.name}?`)) {
      return;
    }
    try {
      await api.put(`/users/admin/drivers/${driver.rawId}/approve`);
      alert('Phê duyệt và kích hoạt tài xế thành công!');
      setReviewProfile(null);
      fetchDrivers(page);
    } catch (error) {
      alert(extractApiError(error, 'Có lỗi xảy ra khi phê duyệt!'));
    }
  };

  const handleRejectDriver = async (driver) => {
    const reason = window.prompt(
      `Nhập lý do từ chối hồ sơ tài xế ${driver.name} (có thể bỏ trống):`,
      '',
    );
    if (reason === null) {
      return;
    }
    try {
      await api.put(`/users/admin/drivers/${driver.rawId}/reject`, {
        reason: reason.trim(),
      });
      alert(`Đã từ chối hồ sơ tài xế ${driver.name}.`);
      setReviewProfile(null);
      fetchDrivers(page);
    } catch (error) {
      alert(extractApiError(error, 'Có lỗi xảy ra khi từ chối hồ sơ!'));
    }
  };

  const handleToggleLock = async (driver) => {
    const isLocked = driver.status === 'LOCKED';
    const action = isLocked ? 'MỞ KHÓA' : 'KHÓA';
    const endpoint = isLocked
      ? `/users/admin/drivers/${driver.rawId}/approve`
      : `/users/admin/drivers/${driver.rawId}/lock`;

    if (!window.confirm(`Bạn có chắc muốn ${action} tài khoản của ${driver.name}?`)) {
      return;
    }

    try {
      await api.put(endpoint);
      alert(`Đã ${action.toLowerCase()} thành công tài khoản của ${driver.name}`);
      fetchDrivers(page);
    } catch (error) {
      alert(extractApiError(error, 'Có lỗi xảy ra khi cập nhật trạng thái tài xế!'));
    }
  };

  const getStatusBadge = (status) => {
    switch (status) {
      case 'ACTIVE':
        return (
          <span style={{ ...styles.badge, backgroundColor: '#C6F6D5', color: '#22543D' }}>
            Đang hoạt động
          </span>
        );
      case 'PENDING':
        return (
          <span style={{ ...styles.badge, backgroundColor: '#FEFCBF', color: '#B7791F' }}>
            Chờ duyệt
          </span>
        );
      case 'LOCKED':
      case 'REJECTED':
        return (
          <span style={{ ...styles.badge, backgroundColor: '#FED7D7', color: '#C53030' }}>
            {status === 'REJECTED' ? 'Đã từ chối' : 'Đã khóa'}
          </span>
        );
      default:
        return (
          <span style={{ ...styles.badge, backgroundColor: '#EDF2F7', color: '#4A5568' }}>
            {status}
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
        <FaMotorcycle style={{ color: '#1E88E5' }} /> Quản lý Đối tác Tài xế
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
            placeholder="Tìm kiếm mã TX, tên, SĐT..."
            style={{ border: 'none', outline: 'none', width: '100%' }}
            value={searchTerm}
            onChange={(e) => setSearchTerm(e.target.value)}
          />
        </div>
        <select
          style={styles.selectInput}
          value={filterStatus}
          onChange={(e) => setFilterStatus(e.target.value)}
        >
          <option value="ALL">Tất cả trạng thái</option>
          <option value="ACTIVE">Đang hoạt động</option>
          <option value="PENDING">Chờ duyệt hồ sơ</option>
          <option value="LOCKED">Đã khóa</option>
          <option value="REJECTED">Đã từ chối</option>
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
              <th style={styles.th}>Mã TX</th>
              <th style={styles.th}>Tài xế</th>
              <th style={styles.th}>Phương tiện</th>
              <th style={styles.th}>Tổng chuyến</th>
              <th style={styles.th}>Trạng thái</th>
              <th style={styles.th}>Thao tác</th>
            </tr>
          </thead>
          <tbody>
            {loading ? (
              <tr>
                <td colSpan="6" style={{ textAlign: 'center', padding: '30px', color: '#718096' }}>
                  Đang tải danh sách tài xế...
                </td>
              </tr>
            ) : filteredDrivers.length > 0 ? (
              filteredDrivers.map((d) => (
                <tr key={d.id} style={styles.tr}>
                  <td style={styles.td}>
                    <strong>{d.id}</strong>
                  </td>
                  <td style={styles.td}>
                    <div>
                      <strong>{d.name}</strong>
                    </div>
                    <div style={{ fontSize: '12px', color: '#718096' }}>{d.phone}</div>
                  </td>
                  <td style={styles.td}>
                    <div style={{ fontSize: '13px', fontWeight: '600' }}>
                      {d.profile.vehicle_info.make}
                    </div>
                    <div style={{ fontSize: '12px', color: '#718096' }}>
                      BKS: {d.profile.vehicle_info.plate}
                    </div>
                  </td>
                  <td style={styles.td}>
                    <strong>{d.totalOrders}</strong> chuyến
                  </td>
                  <td style={styles.td}>{getStatusBadge(d.status)}</td>
                  <td style={styles.td}>
                    <div style={{ display: 'flex', gap: '10px', flexWrap: 'wrap' }}>
                      <button
                        onClick={() => setReviewProfile(d)}
                        style={styles.approveBtn}
                      >
                        <FaIdCard /> {d.status === 'PENDING' ? 'Duyệt hồ sơ' : 'Xem hồ sơ'}
                      </button>

                      {d.status !== 'PENDING' &&
                        (d.status === 'LOCKED' ? (
                          <button
                            onClick={() => handleToggleLock(d)}
                            style={styles.unlockBtn}
                          >
                            <FaUnlock /> Mở khóa
                          </button>
                        ) : (
                          <button
                            onClick={() => handleToggleLock(d)}
                            style={styles.dangerBtn}
                          >
                            <FaLock /> Khóa
                          </button>
                        ))}
                    </div>
                  </td>
                </tr>
              ))
            ) : (
              <tr>
                <td colSpan="6" style={{ textAlign: 'center', padding: '30px', color: '#718096' }}>
                  Không tìm thấy đối tác tài xế nào.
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

      {reviewProfile && (
        <div style={styles.modalOverlay}>
          <div style={{ ...styles.modalContent, width: '900px' }}>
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
                <FaIdCard color="#1E88E5" /> Chi tiết hồ sơ Đối tác
              </h2>
              <button
                onClick={() => setReviewProfile(null)}
                style={{ background: 'none', border: 'none', cursor: 'pointer', color: '#A0AEC0' }}
              >
                <FaTimes size={24} />
              </button>
            </div>

            <div style={{ display: 'flex', gap: '25px', marginBottom: '20px' }}>
              <div style={{ flex: 1.5 }}>
                <h4 style={{ margin: '0 0 15px 0', color: '#4A5568' }}>
                  Giấy tờ Đối tác cung cấp
                </h4>
                <div style={styles.docsGrid}>
                  <div style={styles.imageBox}>
                    <p style={styles.imageLabel}>CCCD/CMND (Mặt trước)</p>
                    <img
                      src={reviewProfile.profile.id_card_image_url}
                      style={styles.docImage}
                      onClick={() =>
                        setZoomedImage(reviewProfile.profile.id_card_image_url)
                      }
                      alt="CCCD Trước"
                    />
                  </div>
                  <div style={styles.imageBox}>
                    <p style={styles.imageLabel}>CCCD/CMND (Mặt sau)</p>
                    <img
                      src={reviewProfile.profile.id_card_back_url}
                      style={styles.docImage}
                      onClick={() =>
                        setZoomedImage(reviewProfile.profile.id_card_back_url)
                      }
                      alt="CCCD Sau"
                    />
                  </div>
                  <div style={styles.imageBox}>
                    <p style={styles.imageLabel}>Bằng lái xe</p>
                    <img
                      src={reviewProfile.profile.driver_license_url}
                      style={styles.docImage}
                      onClick={() =>
                        setZoomedImage(reviewProfile.profile.driver_license_url)
                      }
                      alt="Bằng lái"
                    />
                  </div>
                  <div style={styles.imageBox}>
                    <p style={styles.imageLabel}>Đăng ký xe (Cà vẹt)</p>
                    <img
                      src={reviewProfile.profile.vehicle_reg_url}
                      style={styles.docImage}
                      onClick={() =>
                        setZoomedImage(reviewProfile.profile.vehicle_reg_url)
                      }
                      alt="Đăng ký xe"
                    />
                  </div>
                </div>
              </div>

              <div style={{ flex: 1 }}>
                <h4 style={{ margin: '0 0 10px 0', color: '#4A5568' }}>Thông tin cá nhân</h4>
                <div
                  style={{
                    backgroundColor: '#F7FAFC',
                    padding: '15px',
                    borderRadius: '8px',
                    marginBottom: '15px',
                    border: '1px solid #E2E8F0',
                  }}
                >
                  <p style={{ margin: '0 0 8px 0', fontSize: '14px' }}>
                    Họ tên: <strong>{reviewProfile.name}</strong>
                  </p>
                  <p style={{ margin: '0 0 8px 0', fontSize: '14px' }}>
                    SĐT: <strong>{reviewProfile.phone}</strong>
                  </p>
                  <p style={{ margin: '0', fontSize: '14px' }}>
                    Địa chỉ: <strong>{reviewProfile.address}</strong>
                  </p>
                </div>

                <h4 style={{ margin: '0 0 10px 0', color: '#4A5568' }}>Thông tin xe</h4>
                <div
                  style={{
                    backgroundColor: '#F7FAFC',
                    padding: '15px',
                    borderRadius: '8px',
                    border: '1px solid #E2E8F0',
                  }}
                >
                  <p style={{ margin: '0 0 8px 0', fontSize: '14px' }}>
                    Loại / Dòng xe: <strong>{reviewProfile.profile.vehicle_info.make}</strong>
                  </p>
                  <p style={{ margin: '0', fontSize: '14px' }}>
                    Biển số:{' '}
                    <strong style={{ color: '#1E88E5' }}>
                      {reviewProfile.profile.vehicle_info.plate}
                    </strong>
                  </p>
                </div>
              </div>
            </div>

            <div
              style={{
                display: 'flex',
                justifyContent: 'flex-end',
                gap: '15px',
                borderTop: '1px solid #E2E8F0',
                paddingTop: '15px',
              }}
            >
              {reviewProfile.status === 'PENDING' ? (
                <>
                  <button
                    onClick={() => handleRejectDriver(reviewProfile)}
                    style={{
                      padding: '12px 20px',
                      borderRadius: '8px',
                      border: '1px solid #E53E3E',
                      backgroundColor: 'white',
                      color: '#E53E3E',
                      cursor: 'pointer',
                      fontWeight: 'bold',
                      display: 'flex',
                      alignItems: 'center',
                      gap: '5px',
                    }}
                  >
                    <FaTimes /> Từ chối hồ sơ
                  </button>
                  <button
                    onClick={() => handleApproveDriver(reviewProfile)}
                    style={{
                      padding: '12px 20px',
                      borderRadius: '8px',
                      border: 'none',
                      backgroundColor: '#38A169',
                      color: 'white',
                      cursor: 'pointer',
                      fontWeight: 'bold',
                      display: 'flex',
                      alignItems: 'center',
                      gap: '5px',
                    }}
                  >
                    <FaCheck /> Phê duyệt & Kích hoạt
                  </button>
                </>
              ) : (
                <button
                  onClick={() => setReviewProfile(null)}
                  style={{
                    padding: '10px 20px',
                    borderRadius: '8px',
                    border: '1px solid #CBD5E0',
                    backgroundColor: 'white',
                    color: '#4A5568',
                    cursor: 'pointer',
                  }}
                >
                  Đóng
                </button>
              )}
            </div>
          </div>
        </div>
      )}

      {zoomedImage && (
        <div style={styles.zoomOverlay} onClick={() => setZoomedImage(null)}>
          <span style={styles.closeZoom}>&times;</span>
          <img src={zoomedImage} style={styles.zoomedImg} alt="Zoomed Document" />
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
  badge: { padding: '5px 10px', borderRadius: '20px', fontSize: '12px', fontWeight: 'bold', display: 'inline-block' },
  approveBtn: { backgroundColor: '#1E88E5', color: 'white', border: 'none', padding: '8px 12px', borderRadius: '5px', cursor: 'pointer', fontWeight: 'bold', display: 'flex', alignItems: 'center', gap: '5px' },
  dangerBtn: { backgroundColor: '#FFF5F5', color: '#E53E3E', border: '1px solid #FC8181', padding: '6px 12px', borderRadius: '5px', cursor: 'pointer', fontWeight: 'bold', display: 'flex', alignItems: 'center', gap: '5px' },
  unlockBtn: { backgroundColor: '#EBF8FF', color: '#3182CE', border: '1px solid #63B3ED', padding: '6px 12px', borderRadius: '5px', cursor: 'pointer', fontWeight: 'bold', display: 'flex', alignItems: 'center', gap: '5px' },
  paginationBar: { display: 'flex', justifyContent: 'flex-end', alignItems: 'center', gap: '12px', marginTop: '16px' },
  pageBtn: { padding: '8px 14px', borderRadius: '6px', border: '1px solid #CBD5E0', backgroundColor: 'white', cursor: 'pointer' },
  modalOverlay: { position: 'fixed', top: 0, left: 0, width: '100vw', height: '100vh', backgroundColor: 'rgba(0,0,0,0.5)', display: 'flex', justifyContent: 'center', alignItems: 'center', zIndex: 1000 },
  modalContent: { backgroundColor: 'white', padding: '30px', borderRadius: '15px', maxWidth: '90%', boxShadow: '0 10px 25px rgba(0,0,0,0.2)', maxHeight: '90vh', overflowY: 'auto' },
  docsGrid: { display: 'grid', gridTemplateColumns: '1fr 1fr', gap: '15px' },
  imageBox: { display: 'flex', flexDirection: 'column', gap: '6px' },
  imageLabel: { fontSize: '13px', fontWeight: 'bold', color: '#718096', margin: 0 },
  docImage: { width: '100%', height: '130px', objectFit: 'cover', borderRadius: '8px', border: '1px solid #E2E8F0', cursor: 'pointer' },
  zoomOverlay: { position: 'fixed', top: 0, left: 0, right: 0, bottom: 0, backgroundColor: 'rgba(0, 0, 0, 0.85)', zIndex: 9999, display: 'flex', justifyContent: 'center', alignItems: 'center', cursor: 'zoom-out' },
  zoomedImg: { maxWidth: '90%', maxHeight: '90%', objectFit: 'contain', borderRadius: '8px', boxShadow: '0 0 20px rgba(0,0,0,0.5)' },
  closeZoom: { position: 'absolute', top: '20px', right: '30px', color: 'white', fontSize: '40px', fontWeight: 'bold', cursor: 'pointer' },
};
