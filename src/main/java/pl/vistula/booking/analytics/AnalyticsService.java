package pl.vistula.booking.analytics;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.vistula.booking.booking.Booking;
import pl.vistula.booking.booking.BookingRepository;
import pl.vistula.booking.booking.BookingStatus;

@Service
public class AnalyticsService {

    private final AnalyticsRepository analyticsRepository;
    private final BookingRepository bookingRepository;

    public AnalyticsService(AnalyticsRepository analyticsRepository, BookingRepository bookingRepository) {
        this.analyticsRepository = analyticsRepository;
        this.bookingRepository = bookingRepository;
    }

    @Transactional(readOnly = true)
    public UtilizationReport getUtilizationReport(int minEquipmentUnits) {
        int safeMin = Math.max(1, minEquipmentUnits);

        Map<Long, Double> approvedHoursByRoom = new LinkedHashMap<>();
        List<Booking> approved = bookingRepository.findFiltered(null, null, BookingStatus.APPROVED);
        for (Booking b : approved) {
            double hours = Duration.between(b.getStartTime(), b.getEndTime()).toMinutes() / 60.0;
            approvedHoursByRoom.merge(b.getRoom().getId(), hours, Double::sum);
        }

        List<RoomUtilizationRow> rooms = analyticsRepository.fetchRoomUtilizationRaw().stream()
                .map(row -> {
                    Long roomId = ((Number) row[0]).longValue();
                    double hrs = Math.round(approvedHoursByRoom.getOrDefault(roomId, 0.0) * 10.0) / 10.0;
                    return new RoomUtilizationRow(
                            roomId,
                            String.valueOf(row[1]),
                            String.valueOf(row[2]),
                            String.valueOf(row[3]),
                            ((Number) row[4]).intValue(),
                            ((Number) row[5]).longValue(),
                            ((Number) row[6]).longValue(),
                            ((Number) row[7]).longValue(),
                            hrs
                    );
                })
                .toList();

        List<EquipmentDemandRow> equipmentDemand = analyticsRepository.fetchEquipmentDemandRaw(safeMin).stream()
                .map(row -> new EquipmentDemandRow(
                        ((Number) row[0]).longValue(),
                        String.valueOf(row[1]),
                        String.valueOf(row[2]),
                        String.valueOf(row[3]),
                        ((Number) row[4]).intValue(),
                        ((Number) row[5]).longValue(),
                        ((Number) row[6]).longValue()
                ))
                .toList();

        Map<String, Long> statusBreakdown = new LinkedHashMap<>();
        for (BookingStatus status : BookingStatus.values()) {
            statusBreakdown.put(status.name(), 0L);
        }
        long totalBookings = 0L;
        for (Object[] row : analyticsRepository.fetchStatusCountsRaw()) {
            String key = String.valueOf(row[0]);
            long count = ((Number) row[1]).longValue();
            statusBreakdown.put(key, count);
            totalBookings += count;
        }

        return new UtilizationReport(
                totalBookings,
                statusBreakdown,
                rooms,
                equipmentDemand,
                "72564"
        );
    }

    public record RoomUtilizationRow(
            Long roomId,
            String roomCode,
            String roomName,
            String building,
            int capacity,
            long totalBookings,
            long approvedBookings,
            long pendingBookings,
            double approvedHours
    ) {
    }

    public record EquipmentDemandRow(
            Long equipmentId,
            String assetTag,
            String name,
            String category,
            int quantityTotal,
            long bookingCount,
            long totalUnitsRequested
    ) {
    }

    public record UtilizationReport(
            long totalBookings,
            Map<String, Long> statusBreakdown,
            List<RoomUtilizationRow> rooms,
            List<EquipmentDemandRow> equipmentDemand,
            String analyticsContributorStudentId
    ) {
    }
}
