package pl.vistula.booking.booking;

import java.time.Duration;
import java.time.Instant;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.vistula.booking.auth.JwtService.JwtClaims;
import pl.vistula.booking.equipment.Equipment;
import pl.vistula.booking.equipment.EquipmentRepository;
import pl.vistula.booking.error.BadRequestException;
import pl.vistula.booking.error.ConflictException;
import pl.vistula.booking.error.ResourceNotFoundException;
import pl.vistula.booking.room.Room;
import pl.vistula.booking.room.RoomRepository;
import pl.vistula.booking.user.AppUser;
import pl.vistula.booking.user.AppUserRepository;
import pl.vistula.booking.user.Role;

@Service
public class BookingService {

    private static final Logger log = LoggerFactory.getLogger(BookingService.class);
    private static final Set<BookingStatus> ACTIVE_SLOT_STATUSES = EnumSet.of(BookingStatus.PENDING, BookingStatus.APPROVED);
    private static final long MAX_BOOKING_HOURS = 12;

    private final BookingRepository bookingRepository;
    private final RoomRepository roomRepository;
    private final EquipmentRepository equipmentRepository;
    private final AppUserRepository userRepository;

    public BookingService(
            BookingRepository bookingRepository,
            RoomRepository roomRepository,
            EquipmentRepository equipmentRepository,
            AppUserRepository userRepository) {
        this.bookingRepository = bookingRepository;
        this.roomRepository = roomRepository;
        this.equipmentRepository = equipmentRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public List<BookingResponse> listBookings(JwtClaims claims, String scope, Long roomId, BookingStatus status) {
        boolean scheduleView = "schedule".equalsIgnoreCase(scope);
        Long userIdFilter = (claims.role() == Role.ADMIN || scheduleView) ? null : claims.userId();
        BookingStatus statusFilter = scheduleView && status == null ? BookingStatus.APPROVED : status;
        return bookingRepository.findFiltered(userIdFilter, roomId, statusFilter).stream()
                .map(BookingResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public BookingResponse getBooking(Long id, JwtClaims claims) {
        Booking booking = bookingRepository.findDetailedById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found: id=" + id));
        if (claims.role() != Role.ADMIN && !booking.getUser().getId().equals(claims.userId())) {
            throw new AccessDeniedException("You can only view your own booking details");
        }
        return BookingResponse.from(booking);
    }

    @Transactional
    public BookingResponse createBooking(CreateBookingRequest request, JwtClaims claims) {
        validateTimeWindow(request.startTime(), request.endTime());

        AppUser user = userRepository.findById(claims.userId())
                .orElseThrow(() -> new ResourceNotFoundException("Authenticated user not found"));
        Room room = roomRepository.findById(request.roomId())
                .orElseThrow(() -> new ResourceNotFoundException("Room not found: id=" + request.roomId()));
        if (!room.isActive()) {
            throw new ConflictException("Room " + room.getCode() + " is currently inactive for reservations");
        }

        ensureNoRoomOverlap(room, -1L, request.startTime(), request.endTime());

        // Merge duplicate equipment IDs in one request before checking total concurrent stock.
        Map<Long, Integer> mergedEquipment = mergeEquipmentRequests(request.equipment());
        BookingStatus initialStatus = claims.role() == Role.ADMIN ? BookingStatus.APPROVED : BookingStatus.PENDING;
        Booking booking = new Booking(
                user,
                room,
                request.title().trim(),
                request.notes() == null ? "" : request.notes().trim(),
                request.startTime(),
                request.endTime(),
                initialStatus
        );

        for (Map.Entry<Long, Integer> entry : mergedEquipment.entrySet()) {
            Equipment equip = equipmentRepository.findById(entry.getKey())
                    .orElseThrow(() -> new ResourceNotFoundException("Equipment not found: id=" + entry.getKey()));
            ensureEquipmentStockAvailable(equip, entry.getValue(), -1L, request.startTime(), request.endTime());
            booking.addEquipment(new BookingEquipment(equip, entry.getValue()));
        }

        Booking saved = bookingRepository.save(booking);
        log.info("Created booking id={}, room={}, user={}, status={}", saved.getId(), room.getCode(), user.getUsername(), saved.getStatus());
        return BookingResponse.from(bookingRepository.findDetailedById(saved.getId()).orElse(saved));
    }

    @Transactional
    public BookingResponse updateStatus(Long id, BookingStatus targetStatus, JwtClaims claims) {
        Booking booking = bookingRepository.findDetailedById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found: id=" + id));

        if (targetStatus == BookingStatus.APPROVED || targetStatus == BookingStatus.REJECTED) {
            if (claims.role() != Role.ADMIN) {
                throw new AccessDeniedException("Only staff admins can approve or reject bookings");
            }
        } else if (targetStatus == BookingStatus.CANCELLED) {
            if (claims.role() != Role.ADMIN && !booking.getUser().getId().equals(claims.userId())) {
                throw new AccessDeniedException("You can only cancel your own bookings");
            }
        } else {
            throw new BadRequestException("Cannot transition booking back to PENDING");
        }

        if (booking.getStatus() == BookingStatus.CANCELLED || booking.getStatus() == BookingStatus.REJECTED) {
            throw new BadRequestException("Closed booking cannot change status from " + booking.getStatus());
        }

        if (targetStatus == BookingStatus.APPROVED) {
            ensureNoRoomOverlap(booking.getRoom(), booking.getId(), booking.getStartTime(), booking.getEndTime());
            for (BookingEquipment item : booking.getEquipmentItems()) {
                ensureEquipmentStockAvailable(
                        item.getEquipment(),
                        item.getQuantity(),
                        booking.getId(),
                        booking.getStartTime(),
                        booking.getEndTime()
                );
            }
        }

        booking.setStatus(targetStatus);
        Booking updated = bookingRepository.save(booking);
        log.info("Updated booking id={} to status={}", updated.getId(), updated.getStatus());
        return BookingResponse.from(updated);
    }

    @Transactional
    public void deleteBooking(Long id, JwtClaims claims) {
        Booking booking = bookingRepository.findDetailedById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found: id=" + id));
        boolean isOwner = booking.getUser().getId().equals(claims.userId());
        if (claims.role() != Role.ADMIN) {
            if (!isOwner) {
                throw new AccessDeniedException("You can only delete your own bookings");
            }
            if (booking.getStatus() == BookingStatus.APPROVED) {
                throw new BadRequestException("Cancel an approved booking before removing it");
            }
        }
        bookingRepository.delete(booking);
        log.info("Deleted booking id={}", id);
    }

    private void validateTimeWindow(Instant startTime, Instant endTime) {
        if (startTime == null || endTime == null || !endTime.isAfter(startTime)) {
            throw new BadRequestException("End time must be strictly after start time");
        }
        if (Duration.between(startTime, endTime).toHours() > MAX_BOOKING_HOURS) {
            throw new BadRequestException("Single reservation cannot exceed " + MAX_BOOKING_HOURS + " hours");
        }
    }

    private void ensureNoRoomOverlap(Room room, long excludeId, Instant startTime, Instant endTime) {
        long overlaps = bookingRepository.countOverlappingRoomBookings(
                room.getId(), ACTIVE_SLOT_STATUSES, excludeId, startTime, endTime);
        if (overlaps > 0) {
            throw new ConflictException("Room " + room.getCode() + " is already reserved during the selected time window");
        }
    }

    private void ensureEquipmentStockAvailable(
            Equipment equip, int requestedQty, long excludeId, Instant startTime, Instant endTime) {
        if (!equip.isAvailable()) {
            throw new ConflictException("Equipment " + equip.getAssetTag() + " is marked unavailable");
        }
        long reserved = bookingRepository.sumOverlappingEquipmentQuantity(
                equip.getId(), ACTIVE_SLOT_STATUSES, excludeId, startTime, endTime);
        if (reserved + requestedQty > equip.getQuantityTotal()) {
            long remaining = Math.max(0, equip.getQuantityTotal() - reserved);
            throw new ConflictException("Insufficient stock for " + equip.getName() + " (remaining in slot: " + remaining + ")");
        }
    }

    private Map<Long, Integer> mergeEquipmentRequests(List<EquipmentAllocationRequest> items) {
        Map<Long, Integer> merged = new LinkedHashMap<>();
        if (items == null) {
            return merged;
        }
        for (EquipmentAllocationRequest item : items) {
            if (item.quantity() == null || item.quantity() < 1) {
                throw new BadRequestException("Equipment quantity must be at least 1");
            }
            merged.merge(item.equipmentId(), item.quantity(), Integer::sum);
        }
        return merged;
    }

    public record EquipmentAllocationRequest(Long equipmentId, Integer quantity) {
    }

    public record CreateBookingRequest(
            Long roomId,
            String title,
            String notes,
            Instant startTime,
            Instant endTime,
            List<EquipmentAllocationRequest> equipment
    ) {
    }

    public record EquipmentLineDto(Long equipmentId, String assetTag, String name, Integer quantity) {
    }

    public record BookingResponse(
            Long id,
            Long roomId,
            String roomCode,
            String roomName,
            String building,
            Long userId,
            String username,
            String requesterName,
            String studentId,
            String title,
            String notes,
            String startTime,
            String endTime,
            BookingStatus status,
            String createdAt,
            List<EquipmentLineDto> equipment
    ) {
        public static BookingResponse from(Booking b) {
            List<EquipmentLineDto> lines = b.getEquipmentItems().stream()
                    .map(item -> new EquipmentLineDto(
                            item.getEquipment().getId(),
                            item.getEquipment().getAssetTag(),
                            item.getEquipment().getName(),
                            item.getQuantity()
                    ))
                    .toList();
            return new BookingResponse(
                    b.getId(),
                    b.getRoom().getId(),
                    b.getRoom().getCode(),
                    b.getRoom().getName(),
                    b.getRoom().getBuilding(),
                    b.getUser().getId(),
                    b.getUser().getUsername(),
                    b.getUser().getFullName(),
                    b.getUser().getStudentId(),
                    b.getTitle(),
                    b.getNotes(),
                    b.getStartTime().toString(),
                    b.getEndTime().toString(),
                    b.getStatus(),
                    b.getCreatedAt().toString(),
                    lines
            );
        }
    }
}
