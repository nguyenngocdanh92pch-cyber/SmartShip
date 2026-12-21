package vn.edu.shipmentservice.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.web.multipart.MultipartFile;
import vn.edu.shipmentservice.dto.ShipmentRequestDTO;
import vn.edu.shipmentservice.dto.ShipmentResponseDTO;
import vn.edu.shipmentservice.entity.ShipmentStatus;

import java.util.List;
import java.util.Map;

public interface ShipmentService {
    ShipmentResponseDTO createShipment(Long senderId, ShipmentRequestDTO request, List<MultipartFile> imageFiles, String voucherCode);
    List<ShipmentResponseDTO> getHistoryBySender(Long senderId);
    ShipmentResponseDTO getLatestShipmentBySender(Long senderId);
    ShipmentResponseDTO getShipmentDetail(Long id, Long requesterId, boolean isAdmin);
    void rateShipment(Long shipmentId, Long senderId, int rating);
    List<ShipmentResponseDTO> getAvailableShipments(Double lat, Double lng);
    ShipmentResponseDTO acceptShipment(Long shipmentId, Long driverId, String vehicleType, String licensePlate,
                                       String vehicleBrand, String vehicleModel, String vehicleColor);
    ShipmentResponseDTO updateShipmentStatus(Long shipmentId, Long actorId, boolean isAdmin, ShipmentStatus newStatus);
    ShipmentResponseDTO cancelShipment(Long shipmentId, Long actorId, boolean isAdmin);
    List<ShipmentResponseDTO> getAcceptedShipmentsByDriver(Long driverId);
    Page<ShipmentResponseDTO> getAllShipments(Pageable pageable);
    void autoRepublishStuckOrders();
    void republishSingleOrder(Long shipmentId);
    int republishAllStuckOrders();
    void notifyDriverArrivedAtPickup(Long shipmentId, Long driverId);
    Map<String, Object> getAdminDashboardStats();
    Map<String, Object> getAnalytics();
    Map<String, Object> getLiveOperations();
}
