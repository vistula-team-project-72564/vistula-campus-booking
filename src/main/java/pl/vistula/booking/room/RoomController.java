package pl.vistula.booking.room;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import pl.vistula.booking.error.ConflictException;
import pl.vistula.booking.error.ResourceNotFoundException;

@RestController
@RequestMapping("/api/rooms")
public class RoomController {

    private final RoomRepository roomRepository;

    public RoomController(RoomRepository roomRepository) {
        this.roomRepository = roomRepository;
    }

    @GetMapping
    public List<Room> list(
            @RequestParam(required = false) String building,
            @RequestParam(required = false) Integer minCapacity,
            @RequestParam(required = false, defaultValue = "false") boolean activeOnly,
            @RequestParam(required = false) String q) {
        String cleanBuilding = building == null ? "" : building.trim();
        String cleanQuery = q == null ? "" : q.trim();
        int cap = minCapacity == null ? 0 : Math.max(0, minCapacity);
        return roomRepository.search(cleanBuilding, cap, activeOnly, cleanQuery);
    }

    @GetMapping("/{id}")
    public Room getOne(@PathVariable Long id) {
        return roomRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Room not found: id=" + id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    @SecurityRequirement(name = "bearerAuth")
    public Room create(@Valid @RequestBody RoomRequest request) {
        String code = request.code().trim().toUpperCase();
        if (roomRepository.existsByCodeIgnoreCase(code)) {
            throw new ConflictException("Room code already exists: " + code);
        }
        return roomRepository.save(new Room(
                code,
                request.name().trim(),
                request.building().trim(),
                request.capacity(),
                request.roomType().trim(),
                request.active() == null || request.active()
        ));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @SecurityRequirement(name = "bearerAuth")
    public Room update(@PathVariable Long id, @Valid @RequestBody RoomRequest request) {
        Room room = getOne(id);
        String code = request.code().trim().toUpperCase();
        if (roomRepository.existsByCodeIgnoreCaseAndIdNot(code, id)) {
            throw new ConflictException("Room code already exists: " + code);
        }
        room.setCode(code);
        room.setName(request.name().trim());
        room.setBuilding(request.building().trim());
        room.setCapacity(request.capacity());
        room.setRoomType(request.roomType().trim());
        if (request.active() != null) {
            room.setActive(request.active());
        }
        return roomRepository.save(room);
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasRole('ADMIN')")
    @SecurityRequirement(name = "bearerAuth")
    public Room toggleStatus(@PathVariable Long id, @RequestBody Map<String, Boolean> body) {
        Room room = getOne(id);
        boolean active = body.getOrDefault("active", !room.isActive());
        room.setActive(active);
        return roomRepository.save(room);
    }

    public record RoomRequest(
            @NotBlank @Size(max = 30) String code,
            @NotBlank @Size(max = 120) String name,
            @NotBlank @Size(max = 80) String building,
            @NotNull @Min(1) Integer capacity,
            @NotBlank @Size(max = 60) String roomType,
            Boolean active
    ) {
    }
}
