package pl.vistula.booking.equipment;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EquipmentRepository extends JpaRepository<Equipment, Long> {

    boolean existsByAssetTagIgnoreCase(String assetTag);

    boolean existsByAssetTagIgnoreCaseAndIdNot(String assetTag, Long id);

    @Query("""
            SELECT e FROM Equipment e
            WHERE (:category = '' OR LOWER(e.category) = LOWER(:category))
              AND (:availableOnly = FALSE OR e.available = TRUE)
            ORDER BY e.assetTag ASC
            """)
    List<Equipment> search(@Param("category") String category, @Param("availableOnly") boolean availableOnly);
}
