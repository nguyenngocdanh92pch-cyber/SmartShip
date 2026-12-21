import { useState, useEffect, useCallback } from 'react';
import {
  FaBox,
  FaSearch,
  FaFilter,
  FaEye,
  FaTimes,
  FaMapMarkerAlt,
  FaMotorcycle,
  FaTrashAlt,
  FaExclamationTriangle,
} from 'react-icons/fa';
import api, { unwrapPage, extractApiError } from '../services/api';

const PAGE_SIZE = 20;

export default function ShipmentManagement() {
  const [shipments, setShipments] = useState([]);
  const [loading, setLoading] = useState(true);
  const [errorMsg, setErrorMsg] = useState('');
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(1);

  const [searchTerm, setSearchTerm] = useState('');
  const [filterStatus, setFilterStatus] = useState('ALL');
  const [selectedOrder, setSelectedOrder] = useState(null);
  const [showAdvancedFilter, setShowAdvancedFilter] = useState(false);
  const [minPrice, setMinPrice] = useState('');
  const [maxPrice, setMaxPrice] = useState('');
  const [filterDate, setFilterDate] = useState('');

  const fetchShipments = useCallback(async (pageIndex = 0) => {
    try {
      const response = await api.get('/shipments/list', {
        params: { page: pageIndex, size: PAGE_SIZE },
      });
      const paged = unwrapPage(response.data);
      const sortedData = [...paged.content].sort(
        (a, b) => new Date(b.createdAt) - new Date(a.createdAt),
      );
      setShipments(sortedData);
      setTotalPages(Math.max(paged.totalPages, 1));
      setErrorMsg('');
    } catch (error) {
      setErrorMsg(extractApiError(error, 'Lỗi khi tải danh sách đơn hàng'));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    fetchShipments(page);
    const intervalId = setInterval(() => {
      fetchShipments(page);
    }, 10000);
    return () => clearInterval(intervalId);
  }, [fetchShipments, page]);

  const handleOpenDetail = async (order) => {
    setSelectedOrder(order);
    try {
      const { data } = await api.get(`/shipments/${order.id}`);
      if (data) setSelectedOrder(data);
    } catch {
      // Keep cached row if detail refresh fails
    }
  };

  const getWaitTimeMins = (createdAt) => {
    if (!createdAt) return 0;
    return Math.floor((Date.now() - new Date(createdAt).getTime()) / 60000);
  };

  const getWaitTimeText = (createdAt) => {
    const diffMins = getWaitTimeMins(createdAt);
    if (diffMins < 60) return `${diffMins} phút`;
    const diffHours = Math.floor(diffMins / 60);
    return `${diffHours} giờ ${diffMins % 60} phút`;
  };

  const formatTime = (dateString) => {
    if (!dateString) return '--:-- --/--';
    const date = new Date(dateString);
    return `${date.getHours().toString().padStart(2, '0')}:${date
      .getMinutes()
      .toString()
      .padStart(2, '0')} ${date.getDate()}/${date.getMonth() + 1}`;
  };

  const stuckOrders = shipments.filter(
    (s) => s.status === 'PENDING' && getWaitTimeMins(s.createdAt) >= 10,
  );

  const handleCancelOrder = async (orderId) => {
    if (
      window.confirm(
        `Admin có chắc chắn muốn HỦY ÉP BUỘC đơn hàng SH-${orderId} trên toàn hệ thống không?`,
      )
    ) {
      try {
        await api.put(`/shipments/cancel/${orderId}`);
        alert(`Đã hủy thành công đơn hàng SH-${orderId}!`);
        setSelectedOrder(null);
        fetchShipments(page);
      } catch (error) {
        alert(extractApiError(error, 'Lỗi khi hủy đơn hàng!'));
      }
    }
  };

  const handleRepublish = async (id) => {
    if (!window.confirm(`Xác nhận phát lại tín hiệu cho đơn SH-${id}?`)) {
      return;
    }
    try {
      await api.put(`/shipments/republish/${id}`);
      alert(`Đã phát lại tín hiệu cho đơn SH-${id} thành công!`);
      fetchShipments(page);
    } catch (error) {
      alert(extractApiError(error, 'Lỗi khi phát lại đơn!'));
    }
  };

  const handleRepublishAll = async () => {
    if (
      !window.confirm(
        `Xác nhận phát lại TOÀN BỘ ${stuckOrders.length} đơn hàng đang kẹt?`,
      )
    ) {
      return;
    }
    try {
      const { data } = await api.put('/shipments/republish-all');
      alert(data?.message || 'Đã phát lại hàng loạt thành công!');
      fetchShipments(page);
    } catch (error) {
      alert(extractApiError(error, 'Lỗi khi phát lại hàng loạt!'));
    }
  };

  const clearFilters = () => {
    setSearchTerm('');
    setFilterStatus('ALL');
    setMinPrice('');
    setMaxPrice('');
    setFilterDate('');
  };

  const filteredOrders = shipments.filter((order) => {
    const matchStatus =
      filterStatus === 'ALL'
        ? true
        : filterStatus === 'COMPLETED_GROUP'
          ? ['DELIVERED', 'AT_WAREHOUSE'].includes(order.status)
          : order.status === filterStatus;

    const keyword = String(searchTerm).toLowerCase().trim();
    const matchSearch =
      `sh-${order.id}`.toLowerCase().includes(keyword) ||
      (order.pickupAddress && order.pickupAddress.toLowerCase().includes(keyword)) ||
      (order.deliveryAddress &&
        order.deliveryAddress.toLowerCase().includes(keyword)) ||
      (order.packageDescription &&
        order.packageDescription.toLowerCase().includes(keyword)) ||
      (order.senderName && order.senderName.toLowerCase().includes(keyword)) ||
      (order.senderId && String(order.senderId).includes(keyword)) ||
      (order.driverName && order.driverName.toLowerCase().includes(keyword)) ||
      (order.driverId && String(order.driverId).includes(keyword));

    const cost = Number(order.shippingCost || 0);
    const matchMinPrice = minPrice === '' || cost >= parseInt(minPrice, 10);
    const matchMaxPrice = maxPrice === '' || cost <= parseInt(maxPrice, 10);

    const orderDate = order.createdAt ? String(order.createdAt).substring(0, 10) : '';
    const matchDate = filterDate === '' || orderDate === filterDate;

    return matchStatus && matchSearch && matchMinPrice && matchMaxPrice && matchDate;
  });

  const getStatusBadge = (status) => {
    switch (status) {
      case 'WAITING_PAYMENT':
        return (
          <span style={{ ...styles.badge, backgroundColor: '#E2E8F0', color: '#4A5568' }}>
            Chờ thanh toán
          </span>
        );
      case 'PENDING':
        return (
          <span style={{ ...styles.badge, backgroundColor: '#FEFCBF', color: '#B7791F' }}>
            Chờ tài xế
          </span>
        );
      case 'ACCEPTED':
        return (
          <span style={{ ...styles.badge, backgroundColor: '#EBF8FF', color: '#3182CE' }}>
            Tài xế đã nhận
          </span>
        );
      case 'PICKED_UP':
        return (
          <span style={{ ...styles.badge, backgroundColor: '#E9D8FD', color: '#805AD5' }}>
            Đã lấy hàng
          </span>
        );
      case 'AT_WAREHOUSE':
        return (
          <span style={{ ...styles.badge, backgroundColor: '#FAF5FF', color: '#6B46C1' }}>
            Tại kho
          </span>
        );
      case 'DELIVERING':
        return (
          <span style={{ ...styles.badge, backgroundColor: '#E6FFFA', color: '#234E52' }}>
            Đang giao hàng
          </span>
        );
      case 'DELIVERED':
        return (
          <span style={{ ...styles.badge, backgroundColor: '#C6F6D5', color: '#22543D' }}>
            Hoàn thành
          </span>
        );
      case 'CANCELLED':
        return (
          <span style={{ ...styles.badge, backgroundColor: '#FED7D7', color: '#C53030' }}>
            Đã hủy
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
    <div style={{ paddingBottom: '50px', position: 'relative' }}>
      <h1
        style={{
          color: '#2D3748',
          marginBottom: '25px',
          display: 'flex',
          alignItems: 'center',
          gap: '10px',
        }}
      >
        <FaBox style={{ color: '#DD6B20' }} /> Quản lý Đơn hàng & Vận đơn
      </h1>

      {errorMsg && (
        <div role="alert" style={styles.errorAlert}>
          {errorMsg}
        </div>
      )}

      <div
        style={{
          display: 'flex',
          gap: '15px',
          marginBottom: showAdvancedFilter ? '15px' : '20px',
          flexWrap: 'wrap',
        }}
      >
        <div
          style={{
            display: 'flex',
            alignItems: 'center',
            backgroundColor: 'white',
            padding: '10px 15px',
            borderRadius: '8px',
            border: '1px solid #E2E8F0',
            flex: 1,
            minWidth: '250px',
          }}
        >
          <FaSearch style={{ color: '#A0AEC0', marginRight: '10px' }} />
          <input
            type="text"
            placeholder="Tìm kiếm theo Mã đơn, Địa chỉ, Tên / ID Khách hoặc Tài xế..."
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
          <option value="WAITING_PAYMENT">Chờ thanh toán</option>
          <option value="PENDING">Chờ tài xế</option>
          <option value="ACCEPTED">Tài xế đã nhận</option>
          <option value="PICKED_UP">Đã lấy hàng</option>
          <option value="AT_WAREHOUSE">Tại kho</option>
          <option value="DELIVERING">Đang giao hàng</option>
          <option value="COMPLETED_GROUP">Hoàn thành</option>
          <option value="CANCELLED">Đã hủy</option>
        </select>
        <button
          onClick={() => setShowAdvancedFilter(!showAdvancedFilter)}
          style={showAdvancedFilter ? styles.filterBtnActive : styles.filterBtn}
        >
          <FaFilter /> Lọc nâng cao
        </button>
      </div>

      {showAdvancedFilter && (
        <div
          style={{
            backgroundColor: '#F7FAFC',
            padding: '20px',
            borderRadius: '8px',
            border: '1px dashed #CBD5E0',
            marginBottom: '20px',
            display: 'flex',
            gap: '20px',
            flexWrap: 'wrap',
            alignItems: 'flex-end',
          }}
        >
          <div>
            <label style={styles.label}>Ngày tạo đơn:</label>
            <input
              type="date"
              style={styles.selectInput}
              value={filterDate}
              onChange={(e) => setFilterDate(e.target.value)}
            />
          </div>
          <div>
            <label style={styles.label}>Giá cước tối thiểu (VNĐ):</label>
            <input
              type="number"
              placeholder="VD: 20000"
              style={styles.selectInput}
              value={minPrice}
              onChange={(e) => setMinPrice(e.target.value)}
            />
          </div>
          <div>
            <label style={styles.label}>Giá cước tối đa (VNĐ):</label>
            <input
              type="number"
              placeholder="VD: 100000"
              style={styles.selectInput}
              value={maxPrice}
              onChange={(e) => setMaxPrice(e.target.value)}
            />
          </div>
          <button onClick={clearFilters} style={styles.clearBtn}>
            <FaTrashAlt /> Xóa bộ lọc
          </button>
        </div>
      )}

      {stuckOrders.length > 0 && (
        <div
          style={{
            backgroundColor: '#FFF5F5',
            border: '1px solid #FC8181',
            borderRadius: '12px',
            marginBottom: '25px',
            overflow: 'hidden',
          }}
        >
          <div
            style={{
              padding: '15px 20px',
              backgroundColor: '#FED7D7',
              color: '#C53030',
              fontWeight: 'bold',
              display: 'flex',
              justifyContent: 'space-between',
              alignItems: 'center',
            }}
          >
            <div style={{ display: 'flex', alignItems: 'center', gap: '10px' }}>
              <FaExclamationTriangle /> Cảnh báo: Có {stuckOrders.length} đơn hàng bị kẹt chờ tài xế quá lâu!
            </div>
            <button
              onClick={handleRepublishAll}
              style={{
                backgroundColor: '#C53030',
                color: 'white',
                border: 'none',
                padding: '8px 15px',
                borderRadius: '6px',
                cursor: 'pointer',
                fontWeight: 'bold',
                fontSize: '13px',
              }}
            >
              Phát lại TẤT CẢ ({stuckOrders.length})
            </button>
          </div>
          <table style={{ width: '100%', borderCollapse: 'collapse' }}>
            <tbody>
              {stuckOrders.slice(0, 3).map((order) => (
                <tr key={order.id} style={{ borderBottom: '1px solid #FC8181' }}>
                  <td style={{ ...styles.td, color: '#C53030', padding: '12px 20px' }}>
                    <strong>SH-{order.id}</strong>
                  </td>
                  <td style={{ ...styles.td, padding: '12px 20px' }}>
                    {order.senderName || `KH #${order.senderId}`}
                  </td>
                  <td style={{ ...styles.td, padding: '12px 20px' }}>
                    Lấy: {order.pickupAddress?.substring(0, 30)}
                  </td>
                  <td style={{ ...styles.td, padding: '12px 20px' }}>
                    <span style={{ color: '#E53E3E', fontWeight: 'bold' }}>
                      Chờ: {getWaitTimeText(order.createdAt)}
                    </span>
                  </td>
                  <td style={{ ...styles.td, padding: '12px 20px', textAlign: 'right' }}>
                    <button
                      onClick={() => handleRepublish(order.id)}
                      style={{
                        backgroundColor: '#DD6B20',
                        color: 'white',
                        border: 'none',
                        padding: '8px 15px',
                        borderRadius: '5px',
                        cursor: 'pointer',
                        fontWeight: 'bold',
                        fontSize: '12px',
                      }}
                    >
                      Phát lại đơn ngay
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      <h3 style={{ color: '#4A5568', marginBottom: '15px', fontSize: '16px' }}>
        Danh sách toàn bộ đơn hàng
      </h3>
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
              <th style={styles.th}>Mã đơn</th>
              <th style={styles.th}>Hành trình & Đồ vật</th>
              <th style={styles.th}>Người gửi / Tài xế</th>
              <th style={styles.th}>Phí ship</th>
              <th style={styles.th}>Trạng thái</th>
              <th style={styles.th}>Hành động</th>
            </tr>
          </thead>
          <tbody>
            {loading ? (
              <tr>
                <td colSpan="6" style={{ textAlign: 'center', padding: '30px', color: '#718096' }}>
                  Đang tải dữ liệu vận đơn...
                </td>
              </tr>
            ) : filteredOrders.length > 0 ? (
              filteredOrders.map((order) => (
                <tr key={order.id} style={styles.tr}>
                  <td style={styles.td}>
                    <strong>SH-{order.id}</strong>
                    <br />
                    <span style={{ fontSize: '12px', color: '#A0AEC0' }}>
                      {formatTime(order.createdAt)}
                    </span>
                  </td>
                  <td style={styles.td}>
                    <div style={{ fontSize: '13px', marginBottom: '4px' }}>
                      <span style={{ color: '#3182CE', fontWeight: 'bold' }}>Lấy hàng:</span>{' '}
                      {order.pickupAddress}
                    </div>
                    <div style={{ fontSize: '13px', marginBottom: '4px' }}>
                      <span style={{ color: '#E53E3E', fontWeight: 'bold' }}>Giao đến:</span>{' '}
                      {order.deliveryAddress || 'Chưa cập nhật'}
                    </div>
                    <div style={{ fontSize: '13px', marginBottom: '4px' }}>
                      <span style={{ color: '#38A169', fontWeight: 'bold' }}>Đồ vật:</span>{' '}
                      {order.packageDescription || 'Không có mô tả'}
                    </div>
                    <div style={{ fontSize: '13px' }}>
                      <span style={{ color: '#DD6B20', fontWeight: 'bold' }}>Phương tiện:</span>{' '}
                      {order.vehicleType || 'MOTORBIKE'}
                    </div>
                  </td>
                  <td style={styles.td}>
                    <div style={{ fontSize: '13px', marginBottom: '4px' }}>
                      Gửi: <strong>{order.senderName || `KH #${order.senderId}`}</strong>
                    </div>
                    <div style={{ fontSize: '13px' }}>
                      TX:{' '}
                      <strong style={{ color: !order.driverId ? '#E53E3E' : '#2D3748' }}>
                        {order.driverId
                          ? order.driverName || `TX #${order.driverId}`
                          : 'Chưa có'}
                      </strong>
                    </div>
                  </td>
                  <td style={styles.td}>
                    <strong>{Number(order.shippingCost || 0).toLocaleString('vi-VN')}đ</strong>
                  </td>
                  <td style={styles.td}>{getStatusBadge(order.status)}</td>
                  <td style={styles.td}>
                    <button onClick={() => handleOpenDetail(order)} style={styles.iconBtn}>
                      <FaEye /> Chi tiết
                    </button>
                  </td>
                </tr>
              ))
            ) : (
              <tr>
                <td colSpan="6" style={{ textAlign: 'center', padding: '30px', color: '#718096' }}>
                  Không tìm thấy đơn hàng nào phù hợp với bộ lọc.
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

      {selectedOrder && (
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
              <h2 style={{ margin: '0', color: '#2D3748' }}>
                Chi tiết Đơn hàng:{' '}
                <span style={{ color: '#1E88E5' }}>SH-{selectedOrder.id}</span>
              </h2>
              <button
                onClick={() => setSelectedOrder(null)}
                style={{ background: 'none', border: 'none', cursor: 'pointer', color: '#A0AEC0' }}
              >
                <FaTimes size={24} />
              </button>
            </div>
            <div style={{ display: 'flex', gap: '30px' }}>
              <div style={{ flex: 1 }}>
                <h4 style={{ margin: '0 0 15px 0', color: '#4A5568' }}>
                  Thông tin hành trình
                </h4>
                <div style={{ backgroundColor: '#F7FAFC', padding: '15px', borderRadius: '8px', marginBottom: '20px' }}>
                  <div style={{ display: 'flex', gap: '10px', marginBottom: '10px' }}>
                    <FaMapMarkerAlt color="#3182CE" />
                    <div>
                      <small>Địa chỉ lấy hàng:</small>
                      <br />
                      <strong>{selectedOrder.pickupAddress}</strong>
                    </div>
                  </div>
                  <div style={{ display: 'flex', gap: '10px', marginBottom: '10px' }}>
                    <FaMapMarkerAlt color="#E53E3E" />
                    <div>
                      <small>Địa chỉ giao đến:</small>
                      <br />
                      <strong>{selectedOrder.deliveryAddress || 'Chưa cập nhật'}</strong>
                    </div>
                  </div>
                  <div style={{ display: 'flex', gap: '10px', marginBottom: '10px' }}>
                    <FaBox color="#38A169" />
                    <div>
                      <small>Mô tả gói hàng:</small>
                      <br />
                      <strong>{selectedOrder.packageDescription || 'Không có mô tả'}</strong>
                    </div>
                  </div>
                  <div style={{ display: 'flex', gap: '10px' }}>
                    <FaMotorcycle color="#DD6B20" style={{ marginTop: '3px' }} />
                    <div>
                      <small>Phương tiện:</small>
                      <br />
                      <strong>{selectedOrder.vehicleType || 'MOTORBIKE'}</strong>
                    </div>
                  </div>
                </div>
                <h4 style={{ margin: '0 0 15px 0', color: '#4A5568' }}>
                  Trạng thái hiện tại
                </h4>
                <div>{getStatusBadge(selectedOrder.status)}</div>
              </div>
              <div style={{ flex: 1 }}>
                <h4 style={{ margin: '0 0 15px 0', color: '#4A5568' }}>
                  Thông tin đối tác
                </h4>
                <div style={{ backgroundColor: 'white', border: '1px solid #E2E8F0', padding: '15px', borderRadius: '8px', marginBottom: '15px' }}>
                  <p style={{ margin: '0 0 5px 0', fontSize: '13px' }}>
                    Người gửi:{' '}
                    <strong>
                      {selectedOrder.senderName || `KH #${selectedOrder.senderId}`}
                    </strong>
                  </p>
                  <p style={{ margin: 0, fontSize: '13px' }}>
                    Tài xế:{' '}
                    <strong style={{ color: selectedOrder.driverId ? '#2D3748' : '#E53E3E' }}>
                      {selectedOrder.driverId
                        ? selectedOrder.driverName || `TX #${selectedOrder.driverId}`
                        : 'Chưa có'}
                    </strong>
                  </p>
                </div>
                <h4 style={{ margin: '0 0 15px 0', color: '#4A5568' }}>Chi tiết cước phí</h4>
                <div style={{ backgroundColor: 'white', border: '1px solid #E2E8F0', padding: '15px', borderRadius: '8px' }}>
                  <div style={{ display: 'flex', justifyContent: 'space-between', marginBottom: '5px', fontSize: '13px' }}>
                    <span>Giá trị kiện hàng:</span>
                    <strong>
                      {Number(selectedOrder.packageValue || 0).toLocaleString('vi-VN')}đ
                    </strong>
                  </div>
                  <div style={{ display: 'flex', justifyContent: 'space-between', paddingTop: '10px', borderTop: '1px dashed #E2E8F0', marginTop: '10px' }}>
                    <span style={{ fontWeight: 'bold' }}>Phí vận chuyển:</span>
                    <strong style={{ color: '#1E88E5', fontSize: '18px' }}>
                      {Number(selectedOrder.shippingCost || 0).toLocaleString('vi-VN')}đ
                    </strong>
                  </div>
                </div>

                <div style={{ marginTop: '15px', padding: '15px', backgroundColor: '#F7FAFC', borderRadius: '8px' }}>
                  <h4 style={{ margin: '0 0 10px 0', color: '#2D3748' }}>Chi tiết thanh toán</h4>
                  <p style={{ margin: '5px 0', fontSize: '15px' }}>
                    <strong>Trạng thái: </strong>
                    {['PENDING', 'ACCEPTED', 'PICKED_UP', 'AT_WAREHOUSE', 'DELIVERING', 'DELIVERED'].includes(
                      selectedOrder.status,
                    ) ? (
                      <span style={{ color: 'green', fontWeight: 'bold' }}>Đã thanh toán</span>
                    ) : (
                      <span style={{ color: 'red', fontWeight: 'bold' }}>Chưa thanh toán</span>
                    )}
                  </p>
                </div>
              </div>
            </div>
            <div style={{ display: 'flex', justifyContent: 'flex-end', gap: '10px', marginTop: '25px', paddingTop: '15px', borderTop: '1px solid #E2E8F0' }}>
              {['WAITING_PAYMENT', 'PENDING', 'ACCEPTED'].includes(selectedOrder.status) && (
                <button
                  onClick={() => handleCancelOrder(selectedOrder.id)}
                  style={styles.dangerBtn}
                >
                  Hủy ép buộc
                </button>
              )}
              <button onClick={() => setSelectedOrder(null)} style={styles.primaryBtn}>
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
  badge: { padding: '5px 10px', borderRadius: '20px', fontSize: '12px', fontWeight: 'bold', display: 'inline-block' },
  selectInput: { padding: '10px', borderRadius: '8px', border: '1px solid #E2E8F0', outline: 'none', color: '#4A5568', backgroundColor: 'white', cursor: 'pointer' },
  label: { display: 'block', fontSize: '12px', fontWeight: 'bold', color: '#718096', marginBottom: '5px' },
  filterBtn: { backgroundColor: '#EDF2F7', color: '#2D3748', border: '1px solid #CBD5E0', padding: '10px 15px', borderRadius: '8px', cursor: 'pointer', fontWeight: 'bold', display: 'flex', alignItems: 'center', gap: '5px' },
  filterBtnActive: { backgroundColor: '#1E88E5', color: 'white', border: '1px solid #1E88E5', padding: '10px 15px', borderRadius: '8px', cursor: 'pointer', fontWeight: 'bold', display: 'flex', alignItems: 'center', gap: '5px' },
  clearBtn: { backgroundColor: 'transparent', color: '#E53E3E', border: 'none', cursor: 'pointer', fontWeight: 'bold', display: 'flex', alignItems: 'center', gap: '5px', padding: '10px' },
  iconBtn: { backgroundColor: 'transparent', color: '#1E88E5', border: 'none', cursor: 'pointer', fontWeight: 'bold', display: 'flex', alignItems: 'center', gap: '5px' },
  paginationBar: { display: 'flex', justifyContent: 'flex-end', alignItems: 'center', gap: '12px', marginTop: '16px' },
  pageBtn: { padding: '8px 14px', borderRadius: '6px', border: '1px solid #CBD5E0', backgroundColor: 'white', cursor: 'pointer' },
  modalOverlay: { position: 'fixed', top: 0, left: 0, width: '100vw', height: '100vh', backgroundColor: 'rgba(0,0,0,0.5)', display: 'flex', justifyContent: 'center', alignItems: 'center', zIndex: 1000 },
  modalContent: { backgroundColor: 'white', padding: '30px', borderRadius: '15px', width: '700px', maxWidth: '90%', boxShadow: '0 10px 25px rgba(0,0,0,0.2)' },
  dangerBtn: { backgroundColor: 'white', color: '#E53E3E', border: '1px solid #E53E3E', padding: '10px 20px', borderRadius: '8px', cursor: 'pointer', fontWeight: 'bold' },
  primaryBtn: { backgroundColor: '#1E88E5', color: 'white', border: 'none', padding: '10px 20px', borderRadius: '8px', cursor: 'pointer', fontWeight: 'bold' },
};
