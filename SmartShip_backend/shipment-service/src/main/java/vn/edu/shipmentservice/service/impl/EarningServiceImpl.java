package vn.edu.shipmentservice.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import vn.edu.shipmentservice.dto.EarningDashboardResponse;
import vn.edu.shipmentservice.entity.Shipment;
import vn.edu.shipmentservice.entity.ShipmentStatus;
import vn.edu.shipmentservice.entity.WalletTransaction;
import vn.edu.shipmentservice.repository.ShipmentRepository;
import vn.edu.shipmentservice.repository.WalletTransactionRepository;
import vn.edu.shipmentservice.service.EarningService;

import java.math.BigDecimal;
import java.time.*;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class EarningServiceImpl implements EarningService {

    private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private final ShipmentRepository shipmentRepository;
    private final WalletTransactionRepository transactionRepository;

    @Override
    public EarningDashboardResponse calculateEarnings(Long driverId, String rawPeriod) {
        String period = normalizePeriod(rawPeriod);
        LocalDate today = LocalDate.now(VN_ZONE);
        LocalDateTime endDate = LocalDateTime.now(VN_ZONE);
        LocalDateTime startDate = switch (period) {
            case "weekly" -> today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).atStartOfDay();
            case "monthly" -> today.with(TemporalAdjusters.firstDayOfMonth()).atStartOfDay();
            default -> today.atStartOfDay();
        };

        List<Shipment> shipments = shipmentRepository.findCompletedByDriverInPeriod(
                driverId, ShipmentStatus.DELIVERED, startDate, endDate);

        List<WalletTransaction> positiveTransactions = transactionRepository
                .findTransactionsByPeriod(driverId, startDate, endDate).stream()
                .filter(t -> t.getAmount() != null && t.getAmount().compareTo(BigDecimal.ZERO) > 0)
                .toList();

        BigDecimal totalEarnings = positiveTransactions.stream()
                .map(WalletTransaction::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        EarningDashboardResponse response = new EarningDashboardResponse();
        response.setTotalEarnings(totalEarnings.doubleValue());
        response.setTotalDeliveries(shipments.size());
        response.setTipsEarned(0.0);
        response.setHoursOnline(calculateEstimatedOnlineHours(shipments));
        response.setChartData(buildChartData(positiveTransactions, period));
        return response;
    }

    private String normalizePeriod(String rawPeriod) {
        if (rawPeriod == null) {
            return "daily";
        }
        return switch (rawPeriod.trim().toLowerCase()) {
            case "weekly" -> "weekly";
            case "monthly" -> "monthly";
            default -> "daily";
        };
    }

    private List<EarningDashboardResponse.ChartPoint> buildChartData(List<WalletTransaction> transactions, String period) {
        List<EarningDashboardResponse.ChartPoint> points = new ArrayList<>();
        if (transactions.isEmpty()) {
            return points;
        }

        if ("daily".equals(period)) {
            Map<Integer, BigDecimal> byHour = transactions.stream().collect(Collectors.groupingBy(
                    t -> t.getCreatedAt().getHour(),
                    Collectors.reducing(BigDecimal.ZERO, WalletTransaction::getAmount, BigDecimal::add)));
            byHour.entrySet().stream()
                    .sorted(Map.Entry.comparingByKey())
                    .forEach(e -> points.add(new EarningDashboardResponse.ChartPoint(
                            String.format("%02d:00", e.getKey()), e.getValue().doubleValue())));
        } else if ("weekly".equals(period)) {
            Map<DayOfWeek, BigDecimal> byDay = transactions.stream().collect(Collectors.groupingBy(
                    t -> t.getCreatedAt().getDayOfWeek(),
                    Collectors.reducing(BigDecimal.ZERO, WalletTransaction::getAmount, BigDecimal::add)));
            byDay.entrySet().stream()
                    .sorted(Comparator.comparingInt(e -> e.getKey().getValue()))
                    .forEach(e -> points.add(new EarningDashboardResponse.ChartPoint(
                            e.getKey().name(), e.getValue().doubleValue())));
        } else {
            Map<Integer, BigDecimal> byDate = transactions.stream().collect(Collectors.groupingBy(
                    t -> t.getCreatedAt().getDayOfMonth(),
                    Collectors.reducing(BigDecimal.ZERO, WalletTransaction::getAmount, BigDecimal::add)));
            byDate.entrySet().stream()
                    .sorted(Map.Entry.comparingByKey())
                    .forEach(e -> points.add(new EarningDashboardResponse.ChartPoint(
                            "Ngày " + e.getKey(), e.getValue().doubleValue())));
        }
        return points;
    }

    private String calculateEstimatedOnlineHours(List<Shipment> shipments) {
        if (shipments == null || shipments.isEmpty()) {
            return "0h 0m";
        }
        long totalMinutes = 0;
        for (Shipment s : shipments) {
            if (s.getAcceptedAt() != null && s.getUpdatedAt() != null && !s.getUpdatedAt().isBefore(s.getAcceptedAt())) {
                long mins = Duration.between(s.getAcceptedAt(), s.getUpdatedAt()).toMinutes();
                totalMinutes += Math.min(mins, 480); // Cap per-order anomaly at 8h
            } else {
                totalMinutes += 20; // Reasonable fallback per delivered order
            }
        }
        return (totalMinutes / 60) + "h " + (totalMinutes % 60) + "m";
    }
}
