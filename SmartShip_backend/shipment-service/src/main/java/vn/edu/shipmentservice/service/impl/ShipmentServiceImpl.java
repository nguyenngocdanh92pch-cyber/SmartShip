package vn.edu.shipmentservice.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.Point;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import vn.edu.shipmentservice.client.AuthServiceClient;
import vn.edu.shipmentservice.client.RoutingServiceClient;
import vn.edu.shipmentservice.dto.ShipmentRequestDTO;
import vn.edu.shipmentservice.dto.ShipmentResponseDTO;
import vn.edu.shipmentservice.dto.UserAuthDTO;
import vn.edu.shipmentservice.entity.PackageImage;
import vn.edu.shipmentservice.entity.Shipment;
import vn.edu.shipmentservice.entity.ShipmentStatus;
import vn.edu.shipmentservice.entity.Voucher;
import vn.edu.shipmentservice.repository.ShipmentRepository;
import vn.edu.shipmentservice.repository.VoucherRepository;
import vn.edu.shipmentservice.service.GcsStorageService;
import vn.edu.shipmentservice.service.ShipmentEventPublisher;
import vn.edu.shipmentservice.service.ShipmentService;
import vn.edu.shipmentservice.service.WalletService;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class ShipmentServiceImpl implements ShipmentService {

    private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final int MAX_PACKAGE_IMAGES = 5;
    private static final BigDecimal BASE_PICKUP_REWARD = new BigDecimal("4000");
    private static final BigDecimal INCENTIVE_BONUS = new BigDecimal("500");
    private static final int INCENTIVE_THRESHOLD = 10;

    private static final Map<ShipmentStatus, Set<ShipmentStatus>> ALLOWED_TRANSITIONS = Map.of(
            ShipmentStatus.WAITING_PAYMENT, Set.of(ShipmentStatus.PENDING, ShipmentStatus.CANCELLED),
            ShipmentStatus.PENDING, Set.of(ShipmentStatus.ACCEPTED, ShipmentStatus.CANCELLED),
            ShipmentStatus.ACCEPTED, Set.of(ShipmentStatus.PICKED_UP, ShipmentStatus.CANCELLED),
            ShipmentStatus.PICKED_UP, Set.of(ShipmentStatus.AT_WAREHOUSE, ShipmentStatus.DELIVERING),
            ShipmentStatus.AT_WAREHOUSE, Set.of(ShipmentStatus.DELIVERING),
            ShipmentStatus.DELIVERING, Set.of(ShipmentStatus.DELIVERED),
            ShipmentStatus.DELIVERED, Set.of(),
            ShipmentStatus.CANCELLED, Set.of()
    );

    private static final List<ShipmentStatus> DAILY_INCENTIVE_STATUSES = List.of(
            ShipmentStatus.AT_WAREHOUSE, ShipmentStatus.DELIVERING, ShipmentStatus.DELIVERED);

    private final ShipmentRepository shipmentRepository;
    private final VoucherRepository voucherRepository;
    private final RoutingServiceClient routingServiceClient;
    private final GcsStorageService gcsStorageService;
    private final WalletService walletService;
    private final AuthServiceClient authServiceClient;
    private final ShipmentEventPublisher eventPublisher;
    private final GeometryFactory geometryFactory = new GeometryFactory();

    @Override
    @Transactional
    public ShipmentResponseDTO createShipment(Long senderId, ShipmentRequestDTO request,
                                              List<MultipartFile> imageFiles, String voucherCodeParam) {
        List<MultipartFile> validImages = imageFiles == null
                ? List.of()
                : imageFiles.stream().filter(f -> f != null && !f.isEmpty()).toList();
        if (validImages.size() > MAX_PACKAGE_IMAGES) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Chỉ được tải lên tối đa " + MAX_PACKAGE_IMAGES + " ảnh cho mỗi đơn hàng");
        }

        RoutingServiceClient.RouteEstimateDTO estimate = routingServiceClient.getEstimate(
                request.getPickupLongitude(),
                request.getPickupLatitude(),
                request.getDeliveryLongitude(),
                request.getDeliveryLatitude(),
                request.getVehicleType().toUpperCase()
        );

        BigDecimal finalCost = estimate.cost();
        String appliedCode = null;
        String effectiveVoucher = (voucherCodeParam != null && !voucherCodeParam.isBlank())
                ? voucherCodeParam.trim().toUpperCase()
                : (request.getVoucherCode() != null && !request.getVoucherCode().isBlank()
                ? request.getVoucherCode().trim().toUpperCase() : null);

        if (effectiveVoucher != null) {
            Voucher voucher = voucherRepository.findByCode(effectiveVoucher)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Mã voucher không tồn tại"));

            int updated = voucherRepository.redeemVoucherAtomically(effectiveVoucher, LocalDateTime.now(VN_ZONE));
            if (updated == 0) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Mã voucher đã hết hạn, bị khóa hoặc đã hết lượt sử dụng");
            }

            BigDecimal discount = voucher.getDiscountAmount() != null ? voucher.getDiscountAmount() : BigDecimal.ZERO;
            if (discount.compareTo(BigDecimal.ZERO) < 0) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Giá trị voucher không hợp lệ");
            }
            finalCost = finalCost.subtract(discount).max(BigDecimal.ZERO);
            appliedCode = effectiveVoucher;
            log.info("Applied voucher {} for senderId={}: original={} final={}", effectiveVoucher, senderId, estimate.cost(), finalCost);
        }

        Point pickupLoc = geometryFactory.createPoint(new Coordinate(request.getPickupLongitude(), request.getPickupLatitude()));
        pickupLoc.setSRID(4326);
        Point deliveryLoc = geometryFactory.createPoint(new Coordinate(request.getDeliveryLongitude(), request.getDeliveryLatitude()));
        deliveryLoc.setSRID(4326);

        Shipment shipment = Shipment.builder()
                .senderId(senderId)
                .pickupAddress(request.getPickupAddress().trim())
                .pickupLocation(pickupLoc)
                .deliveryAddress(request.getDeliveryAddress().trim())
                .deliveryLocation(deliveryLoc)
                .packageDescription(request.getPackageDescription().trim())
                .packageValue(request.getPackageValue())
                .vehicleType(request.getVehicleType().toUpperCase())
                .shippingCost(finalCost)
                .appliedVoucherCode(appliedCode)
                .status(finalCost.compareTo(BigDecimal.ZERO) == 0 ? ShipmentStatus.PENDING : ShipmentStatus.WAITING_PAYMENT)
                .build();

        if (!validImages.isEmpty()) {
            List<PackageImage> images = new ArrayList<>();
            for (MultipartFile file : validImages) {
                try {
                    String imageUrl = gcsStorageService.uploadPackageImage(file);
                    images.add(PackageImage.builder().imageUrl(imageUrl).shipment(shipment).build());
                } catch (IOException e) {
                    log.error("Failed to upload package image: {}", e.getMessage());
                    throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Lỗi tải ảnh kiện hàng lên bộ nhớ đám mây");
                }
            }
            shipment.setPackageImages(images);
        }

        Shipment saved = shipmentRepository.save(shipment);
        return mapToDTOList(List.of(saved)).get(0);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ShipmentResponseDTO> getHistoryBySender(Long senderId) {
        return mapToDTOList(shipmentRepository.findBySenderIdOrderByCreatedAtDesc(senderId));
    }

    @Override
    @Transactional(readOnly = true)
    public ShipmentResponseDTO getLatestShipmentBySender(Long senderId) {
        return shipmentRepository.findFirstBySenderIdOrderByIdDesc(senderId)
                .map(s -> mapToDTOList(List.of(s)).get(0))
                .orElse(null);
    }

    @Override
    @Transactional(readOnly = true)
    public ShipmentResponseDTO getShipmentDetail(Long id, Long requesterId, boolean isAdmin) {
        Shipment shipment = shipmentRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy đơn hàng"));

        if (!isAdmin && !shipment.getSenderId().equals(requesterId) &&
                (shipment.getDriverId() == null || !shipment.getDriverId().equals(requesterId))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Bạn không có quyền truy cập đơn hàng này");
        }
        return mapToDTOList(List.of(shipment)).get(0);
    }

    @Override
    @Transactional
    public void rateShipment(Long shipmentId, Long senderId, int rating) {
        if (rating < 1 || rating > 5) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Điểm đánh giá phải từ 1 đến 5 sao");
        }

        Shipment shipment = shipmentRepository.findByIdForUpdate(shipmentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy đơn hàng"));

        if (!shipment.getSenderId().equals(senderId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Bạn không có quyền đánh giá đơn hàng này");
        }
        if (shipment.getStatus() != ShipmentStatus.AT_WAREHOUSE && shipment.getStatus() != ShipmentStatus.DELIVERED) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Chỉ được đánh giá khi đơn hàng đã hoàn tất");
        }
        if (shipment.getRating() != null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Đơn hàng này đã được đánh giá rồi");
        }

        shipment.setRating(rating);
        shipmentRepository.save(shipment);

        if (shipment.getDriverId() != null) {
            int bonusPoints = rating * 10;
            eventPublisher.publishPointsAwarded("rating:" + shipmentId, shipment.getDriverId(), bonusPoints, false);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<ShipmentResponseDTO> getAvailableShipments(Double lat, Double lng) {
        List<Shipment> shipments;
        if (lat != null && lng != null) {
            validateCoordinates(lat, lng);
            shipments = shipmentRepository.findAvailableShipmentsSortedByDistance(lat, lng);
        } else {
            shipments = shipmentRepository.findByStatus(ShipmentStatus.PENDING);
        }
        return mapToDTOList(shipments);
    }

    @Override
    @Transactional
    public ShipmentResponseDTO acceptShipment(Long shipmentId, Long driverId, String vehicleType, String licensePlate,
                                              String vehicleBrand, String vehicleModel, String vehicleColor) {
        Shipment shipment = shipmentRepository.findByIdForUpdate(shipmentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy đơn hàng"));

        if (shipment.getStatus() != ShipmentStatus.PENDING || shipment.getDriverId() != null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Đơn hàng này đã bị hủy hoặc đã có tài xế nhận");
        }

        shipment.setDriverId(driverId);
        shipment.setStatus(ShipmentStatus.ACCEPTED);
        shipment.setAcceptedAt(LocalDateTime.now(VN_ZONE));
        if (vehicleType != null && !vehicleType.isBlank()) {
            shipment.setVehicleType(vehicleType.trim().toUpperCase());
        }
        if (licensePlate != null && !licensePlate.isBlank()) {
            shipment.setDriverLicensePlate(licensePlate.trim());
        }
        if (vehicleBrand != null) {
            shipment.setDriverVehicleBrand(vehicleBrand.trim());
        }
        if (vehicleModel != null) {
            shipment.setDriverVehicleModel(vehicleModel.trim());
        }
        if (vehicleColor != null) {
            shipment.setDriverVehicleColor(vehicleColor.trim());
        }

        Shipment updated = shipmentRepository.save(shipment);
        eventPublisher.publishNotification(
                shipment.getSenderId(),
                "USER_" + shipment.getSenderId(),
                "Đã có tài xế nhận đơn #" + shipmentId,
                "Tài xế đang trên đường đến điểm lấy hàng cho đơn #" + shipmentId);
        return mapToDTOList(List.of(updated)).get(0);
    }

    @Override
    @Transactional
    public ShipmentResponseDTO updateShipmentStatus(Long shipmentId, Long actorId, boolean isAdmin, ShipmentStatus newStatus) {
        Shipment shipment = shipmentRepository.findByIdForUpdate(shipmentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy đơn hàng"));

        if (!isAdmin && (shipment.getDriverId() == null || !shipment.getDriverId().equals(actorId))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Bạn không có quyền cập nhật đơn hàng này");
        }

        ShipmentStatus currentStatus = shipment.getStatus();
        validateStatusTransition(currentStatus, newStatus);

        if (currentStatus == ShipmentStatus.PICKED_UP && newStatus == ShipmentStatus.AT_WAREHOUSE && shipment.getDriverId() != null) {
            processDriverReward(shipment.getDriverId(), shipmentId);
        }

        shipment.setStatus(newStatus);
        shipment.setUpdatedAt(LocalDateTime.now(VN_ZONE));

        if (newStatus == ShipmentStatus.PICKED_UP) {
            shipment.setPickedUpAt(LocalDateTime.now(VN_ZONE));
        }

        if (newStatus == ShipmentStatus.DELIVERED && shipment.getShippingCost() != null) {
            int pointsEarned = shipment.getShippingCost().divide(new BigDecimal("1000"), 0, RoundingMode.DOWN).intValue();
            if (pointsEarned > 0) {
                eventPublisher.publishPointsAwarded("delivered:" + shipmentId, shipment.getSenderId(), pointsEarned, true);
            }
            eventPublisher.publishNotification(
                    shipment.getSenderId(),
                    "USER_" + shipment.getSenderId(),
                    "Đơn hàng #" + shipmentId + " đã giao thành công",
                    "Cảm ơn bạn đã sử dụng SmartShip!");
        }

        Shipment updated = shipmentRepository.save(shipment);
        return mapToDTOList(List.of(updated)).get(0);
    }

    @Override
    @Transactional
    public ShipmentResponseDTO cancelShipment(Long shipmentId, Long actorId, boolean isAdmin) {
        Shipment shipment = shipmentRepository.findByIdForUpdate(shipmentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy đơn hàng"));

        if (!isAdmin && !shipment.getSenderId().equals(actorId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Bạn không có quyền hủy đơn hàng này");
        }

        validateStatusTransition(shipment.getStatus(), ShipmentStatus.CANCELLED);
        shipment.setStatus(ShipmentStatus.CANCELLED);
        shipment.setUpdatedAt(LocalDateTime.now(VN_ZONE));
        Shipment updated = shipmentRepository.save(shipment);
        return mapToDTOList(List.of(updated)).get(0);
    }

    public static void validateStatusTransition(ShipmentStatus current, ShipmentStatus next) {
        if (current == null || next == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Trạng thái đơn hàng không hợp lệ");
        }
        Set<ShipmentStatus> allowed = ALLOWED_TRANSITIONS.getOrDefault(current, Set.of());
        if (!allowed.contains(next)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Không thể chuyển trạng thái đơn hàng từ " + current + " sang " + next);
        }
    }

    private void processDriverReward(Long driverId, Long shipmentId) {
        LocalDateTime startOfDay = LocalDate.now(VN_ZONE).atStartOfDay();
        long todayCount = shipmentRepository.countDailyCompletedPickupsByDriver(driverId, DAILY_INCENTIVE_STATUSES, startOfDay);

        BigDecimal finalReward = BASE_PICKUP_REWARD;
        String note = "Thưởng lấy hàng về kho đơn #" + shipmentId;
        if (todayCount >= INCENTIVE_THRESHOLD) {
            finalReward = finalReward.add(INCENTIVE_BONUS);
            note += " (Thưởng năng suất 500đ)";
        }
        walletService.addMoneyForTask(driverId, shipmentId, finalReward, note);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ShipmentResponseDTO> getAcceptedShipmentsByDriver(Long driverId) {
        return mapToDTOList(shipmentRepository.findByDriverIdAndStatus(driverId, ShipmentStatus.ACCEPTED));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ShipmentResponseDTO> getAllShipments(Pageable pageable) {
        Page<Shipment> page = shipmentRepository.findAllByOrderByCreatedAtDesc(pageable);
        Map<Long, UserAuthDTO> userMap = fetchUsersForShipments(page.getContent());
        return page.map(s -> toDto(s, userMap));
    }

    @Override
    @Transactional
    public void autoRepublishStuckOrders() {
        int count = republishAllStuckOrders();
        if (count > 0) {
            log.info("Auto-republished {} stuck pending shipments", count);
        }
    }

    @Override
    @Transactional
    public void republishSingleOrder(Long shipmentId) {
        Shipment shipment = shipmentRepository.findByIdForUpdate(shipmentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy đơn hàng"));
        if (shipment.getStatus() != ShipmentStatus.PENDING) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Chỉ có thể đăng lại đơn hàng ở trạng thái PENDING");
        }
        shipment.setRepublishedAt(LocalDateTime.now(VN_ZONE));
        shipmentRepository.save(shipment);
    }

    @Override
    @Transactional
    public int republishAllStuckOrders() {
        LocalDateTime cutoff = LocalDateTime.now(VN_ZONE).minusMinutes(10);
        List<Shipment> stuckOrders = shipmentRepository.findStuckPendingShipments(cutoff);
        LocalDateTime now = LocalDateTime.now(VN_ZONE);
        for (Shipment shipment : stuckOrders) {
            shipment.setRepublishedAt(now);
        }
        if (!stuckOrders.isEmpty()) {
            shipmentRepository.saveAll(stuckOrders);
        }
        return stuckOrders.size();
    }

    @Override
    @Transactional(readOnly = true)
    public void notifyDriverArrivedAtPickup(Long shipmentId, Long driverId) {
        Shipment shipment = shipmentRepository.findById(shipmentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy đơn hàng"));
        if (shipment.getDriverId() == null || !shipment.getDriverId().equals(driverId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Bạn không có quyền thao tác trên đơn hàng này");
        }
        eventPublisher.publishNotification(
                shipment.getSenderId(),
                "USER_" + shipment.getSenderId(),
                "Tài xế đã đến điểm lấy hàng!",
                "Tài xế đã đến điểm lấy hàng cho đơn #" + shipmentId + ". Vui lòng chuẩn bị kiện hàng.");
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, Object> getAdminDashboardStats() {
        LocalDateTime startToday = LocalDate.now(VN_ZONE).atStartOfDay();
        LocalDateTime startTomorrow = startToday.plusDays(1);
        LocalDateTime startYesterday = startToday.minusDays(1);

        Map<String, Object> todayStats = shipmentRepository.getStatsBetween(startToday, startTomorrow);
        Map<String, Object> yesterdayStats = shipmentRepository.getStatsBetween(startYesterday, startToday);

        long ordersToday = ((Number) todayStats.getOrDefault("count", 0L)).longValue();
        BigDecimal revenueToday = todayStats.get("revenue") != null
                ? new BigDecimal(todayStats.get("revenue").toString()) : BigDecimal.ZERO;
        long ordersYesterday = ((Number) yesterdayStats.getOrDefault("count", 0L)).longValue();
        BigDecimal revenueYesterday = yesterdayStats.get("revenue") != null
                ? new BigDecimal(yesterdayStats.get("revenue").toString()) : BigDecimal.ZERO;

        double orderGrowth = ordersYesterday == 0 ? (ordersToday > 0 ? 100.0 : 0.0)
                : ((double) (ordersToday - ordersYesterday) / ordersYesterday) * 100.0;
        double revenueGrowth = revenueYesterday.compareTo(BigDecimal.ZERO) == 0
                ? (revenueToday.compareTo(BigDecimal.ZERO) > 0 ? 100.0 : 0.0)
                : revenueToday.subtract(revenueYesterday)
                .divide(revenueYesterday, 4, RoundingMode.HALF_UP)
                .multiply(BigDecimal.valueOf(100)).doubleValue();

        List<Map<String, Object>> recentActivities = shipmentRepository.findTop5ByOrderByCreatedAtDesc().stream()
                .map(s -> Map.<String, Object>of(
                        "id", s.getId(),
                        "status", s.getStatus().name(),
                        "message", "Đơn hàng #SH-" + s.getId() + " hiện đang ở trạng thái " + s.getStatus().name(),
                        "time", s.getCreatedAt() != null ? s.getCreatedAt().toString() : ""
                ))
                .toList();

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("ordersToday", ordersToday);
        result.put("orderGrowth", Math.round(orderGrowth * 10.0) / 10.0);
        result.put("revenueToday", revenueToday);
        result.put("revenueGrowth", Math.round(revenueGrowth * 10.0) / 10.0);
        result.put("hourlyChart", shipmentRepository.getHourlyStatsToday());
        result.put("recentActivities", recentActivities);
        return result;
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, Object> getAnalytics() {
        BigDecimal totalRevenue = shipmentRepository.getTotalRevenue();
        Long completedOrders = shipmentRepository.countCompletedOrders();
        Long cancelledOrders = shipmentRepository.countCancelledOrders();
        long total = (completedOrders != null ? completedOrders : 0L) + (cancelledOrders != null ? cancelledOrders : 0L);
        double cancelRate = total > 0 ? (cancelledOrders * 100.0 / total) : 0.0;

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("totalRevenue", totalRevenue != null ? totalRevenue : BigDecimal.ZERO);
        result.put("completedOrders", completedOrders != null ? completedOrders : 0L);
        result.put("cancelledOrders", cancelledOrders != null ? cancelledOrders : 0L);
        result.put("cancelRate", Math.round(cancelRate * 10.0) / 10.0);
        result.put("revenueChart", shipmentRepository.getRevenueChartData());
        result.put("peakHoursChart", shipmentRepository.getPeakHourChartData());
        result.put("vehicleDistribution", shipmentRepository.getVehicleDistribution());
        return result;
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, Object> getLiveOperations() {
        LocalDateTime tenMinutesAgo = LocalDateTime.now(VN_ZONE).minusMinutes(10);
        List<Shipment> activeShipments = shipmentRepository.findByStatusIn(
                List.of(ShipmentStatus.PENDING, ShipmentStatus.ACCEPTED, ShipmentStatus.PICKED_UP, ShipmentStatus.DELIVERING));

        List<Map<String, Object>> alerts = new ArrayList<>();
        List<Map<String, Object>> mapOrders = new ArrayList<>();
        long activeCount = 0;

        for (Shipment s : activeShipments) {
            if (s.getStatus() == ShipmentStatus.PENDING) {
                LocalDateTime referenceTime = s.getRepublishedAt() != null ? s.getRepublishedAt() : s.getCreatedAt();
                if (referenceTime != null && referenceTime.isBefore(tenMinutesAgo)) {
                    alerts.add(Map.of(
                            "id", s.getId(),
                            "pickupAddress", s.getPickupAddress() != null ? s.getPickupAddress() : "",
                            "createdAt", referenceTime.toString()));
                }
            } else {
                activeCount++;
                if (s.getPickupLocation() != null) {
                    mapOrders.add(Map.of(
                            "id", s.getId(),
                            "status", s.getStatus().name(),
                            "lat", s.getPickupLocation().getY(),
                            "lng", s.getPickupLocation().getX()));
                }
            }
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("movingOrders", activeCount);
        result.put("alerts", alerts);
        result.put("mapData", mapOrders);
        return result;
    }

    private void validateCoordinates(double lat, double lng) {
        if (!Double.isFinite(lat) || !Double.isFinite(lng) || lat < -90.0 || lat > 90.0 || lng < -180.0 || lng > 180.0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Tọa độ GPS không hợp lệ");
        }
    }

    private List<ShipmentResponseDTO> mapToDTOList(List<Shipment> shipments) {
        if (shipments == null || shipments.isEmpty()) {
            return List.of();
        }
        Map<Long, UserAuthDTO> userMap = fetchUsersForShipments(shipments);
        return shipments.stream().map(s -> toDto(s, userMap)).toList();
    }

    private Map<Long, UserAuthDTO> fetchUsersForShipments(List<Shipment> shipments) {
        Set<Long> ids = new HashSet<>();
        for (Shipment s : shipments) {
            if (s.getSenderId() != null) {
                ids.add(s.getSenderId());
            }
            if (s.getDriverId() != null) {
                ids.add(s.getDriverId());
            }
        }
        return authServiceClient.getUsersBatch(ids);
    }

    private ShipmentResponseDTO toDto(Shipment shipment, Map<Long, UserAuthDTO> userMap) {
        List<String> imageUrls = shipment.getPackageImages() == null ? List.of()
                : shipment.getPackageImages().stream().map(PackageImage::getImageUrl).toList();

        UserAuthDTO sender = userMap.get(shipment.getSenderId());
        UserAuthDTO driver = shipment.getDriverId() != null ? userMap.get(shipment.getDriverId()) : null;

        return ShipmentResponseDTO.builder()
                .id(shipment.getId())
                .senderId(shipment.getSenderId())
                .senderName(sender != null && sender.getFullName() != null ? sender.getFullName() : "Khách hàng")
                .driverId(shipment.getDriverId())
                .driverName(driver != null && driver.getFullName() != null ? driver.getFullName() : "Tài xế")
                .pickupAddress(shipment.getPickupAddress())
                .pickupLongitude(shipment.getPickupLocation() != null ? shipment.getPickupLocation().getX() : 0.0)
                .pickupLatitude(shipment.getPickupLocation() != null ? shipment.getPickupLocation().getY() : 0.0)
                .deliveryAddress(shipment.getDeliveryAddress())
                .deliveryLongitude(shipment.getDeliveryLocation() != null ? shipment.getDeliveryLocation().getX() : 0.0)
                .deliveryLatitude(shipment.getDeliveryLocation() != null ? shipment.getDeliveryLocation().getY() : 0.0)
                .packageDescription(shipment.getPackageDescription())
                .packageValue(shipment.getPackageValue())
                .vehicleType(shipment.getVehicleType())
                .shippingCost(shipment.getShippingCost())
                .status(shipment.getStatus())
                .createdAt(shipment.getCreatedAt())
                .imageUrls(imageUrls)
                .rating(shipment.getRating())
                .build();
    }
}
