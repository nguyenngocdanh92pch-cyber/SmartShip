package vn.edu.routingservice.service;

import java.math.BigDecimal;

public interface RoutingService {

    RouteEstimate calculateDistanceAndCost(double originLng, double originLat,
                                           double destLng, double destLat,
                                           String vehicleType);

    RouteEstimate calculateDistanceForDriver(double originLng, double originLat,
                                             double destLng, double destLat);

    DirectionsRoute optimizeDriverRoute(String coordinates);

    record RouteEstimate(String distance, String duration, BigDecimal cost,
                         double distanceKm, double durationMinutes) {
    }

    record DirectionsRoute(String message, String waypointsData) {
    }
}
