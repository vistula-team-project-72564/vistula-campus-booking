package pl.vistula.booking.room;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RoomRepository extends JpaRepository<Room, Long> {

    boolean existsByCodeIgnoreCase(String code);

    boolean existsByCodeIgnoreCaseAndIdNot(String code, Long id);

    // Empty-string convention prevents PostgreSQL from typing NULL parameters as bytea inside LOWER().
    @Query("""
            SELECT r FROM Room r
            WHERE (:building = '' OR LOWER(r.building) = LOWER(:building))
              AND r.capacity >= :minCapacity
              AND (:activeOnly = FALSE OR r.active = TRUE)
              AND (:q = ''
                   OR LOWER(r.code) LIKE LOWER(CONCAT('%', :q, '%'))
                   OR LOWER(r.name) LIKE LOWER(CONCAT('%', :q, '%'))
                   OR LOWER(r.roomType) LIKE LOWER(CONCAT('%', :q, '%')))
            ORDER BY r.code ASC
            """)
    List<Room> search(
            @Param("building") String building,
            @Param("minCapacity") int minCapacity,
            @Param("activeOnly") boolean activeOnly,
            @Param("q") String q);
}
