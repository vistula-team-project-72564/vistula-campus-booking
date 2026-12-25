package pl.vistula.booking.booking;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BookingRepository extends JpaRepository<Booking, Long> {

    @EntityGraph(attributePaths = {"user", "room", "equipmentItems", "equipmentItems.equipment"})
    @Query("""
            SELECT b FROM Booking b
            WHERE (:userId IS NULL OR b.user.id = :userId)
              AND (:roomId IS NULL OR b.room.id = :roomId)
              AND (:status IS NULL OR b.status = :status)
            ORDER BY b.startTime ASC
            """)
    List<Booking> findFiltered(
            @Param("userId") Long userId,
            @Param("roomId") Long roomId,
            @Param("status") BookingStatus status);

    @EntityGraph(attributePaths = {"user", "room", "equipmentItems", "equipmentItems.equipment"})
    @Query("SELECT b FROM Booking b WHERE b.id = :id")
    Optional<Booking> findDetailedById(@Param("id") Long id);

    // Half-open interval overlap: existing.start < newEnd AND existing.end > newStart allows back-to-back slots.
    @Query("""
            SELECT COUNT(b) FROM Booking b
            WHERE b.room.id = :roomId
              AND b.status IN :activeStatuses
              AND b.id <> :excludeBookingId
              AND b.startTime < :endTime
              AND b.endTime > :startTime
            """)
    long countOverlappingRoomBookings(
            @Param("roomId") Long roomId,
            @Param("activeStatuses") Collection<BookingStatus> activeStatuses,
            @Param("excludeBookingId") long excludeBookingId,
            @Param("startTime") Instant startTime,
            @Param("endTime") Instant endTime);

    @Query("""
            SELECT COALESCE(SUM(be.quantity), 0)
            FROM BookingEquipment be
            JOIN be.booking b
            WHERE be.equipment.id = :equipmentId
              AND b.status IN :activeStatuses
              AND b.id <> :excludeBookingId
              AND b.startTime < :endTime
              AND b.endTime > :startTime
            """)
    long sumOverlappingEquipmentQuantity(
            @Param("equipmentId") Long equipmentId,
            @Param("activeStatuses") Collection<BookingStatus> activeStatuses,
            @Param("excludeBookingId") long excludeBookingId,
            @Param("startTime") Instant startTime,
            @Param("endTime") Instant endTime);
}
