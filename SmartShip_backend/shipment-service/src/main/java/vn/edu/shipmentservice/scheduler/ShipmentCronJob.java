package vn.edu.shipmentservice.scheduler;

import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import vn.edu.shipmentservice.service.ShipmentService;

@Component
@RequiredArgsConstructor
public class ShipmentCronJob {

    private final ShipmentService shipmentService;

    @Scheduled(fixedRate = 60000)
    public void runAutoRepublishTask() {
        shipmentService.autoRepublishStuckOrders();
    }
}
