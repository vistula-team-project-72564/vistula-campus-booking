package pl.vistula.booking.analytics;

import java.util.List;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;
import pl.vistula.booking.booking.Booking;

public interface AnalyticsRepository extends Repository<Booking, Long> {

    @Query(value = """
            SELECT r.id,
                   r.code,
                   r.name,
                   r.building,
                   r.capacity,
                   COUNT(b.id) AS total_bookings,
                   COALESCE(SUM(CASE WHEN b.status = 'APPROVED' THEN 1 ELSE 0 END), 0) AS approved_bookings,
                   COALESCE(SUM(CASE WHEN b.status = 'PENDING' THEN 1 ELSE 0 END), 0) AS pending_bookings
            FROM cb_rooms r
            LEFT JOIN cb_bookings b ON b.room_id = r.id
            GROUP BY r.id, r.code, r.name, r.building, r.capacity
            ORDER BY total_bookings DESC, r.code ASC
            """, nativeQuery = true)
    List<Object[]> fetchRoomUtilizationRaw();

    @Query(value = """
            SELECT e.id,
                   e.asset_tag,
                   e.name,
                   e.category,
                   e.quantity_total,
                   COUNT(DISTINCT be.booking_id) AS booking_count,
                   COALESCE(SUM(be.quantity), 0) AS total_units_requested
            FROM cb_equipment e
            INNER JOIN cb_booking_equipment be ON be.equipment_id = e.id
            INNER JOIN cb_bookings b ON b.id = be.booking_id
            WHERE b.status IN ('PENDING', 'APPROVED')
            GROUP BY e.id, e.asset_tag, e.name, e.category, e.quantity_total
            HAVING COALESCE(SUM(be.quantity), 0) >= :minUnits
            ORDER BY total_units_requested DESC, e.asset_tag ASC
            """, nativeQuery = true)
    List<Object[]> fetchEquipmentDemandRaw(@Param("minUnits") int minUnits);

    @Query(value = """
            SELECT b.status, COUNT(b.id)
            FROM cb_bookings b
            GROUP BY b.status
            ORDER BY b.status ASC
            """, nativeQuery = true)
    List<Object[]> fetchStatusCountsRaw();
}
