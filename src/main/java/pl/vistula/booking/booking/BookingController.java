package pl.vistula.booking.booking;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import pl.vistula.booking.auth.JwtService.JwtClaims;
import pl.vistula.booking.booking.BookingService.BookingResponse;
import pl.vistula.booking.booking.BookingService.CreateBookingRequest;
import pl.vistula.booking.booking.BookingService.EquipmentAllocationRequest;

@RestController
@RequestMapping("/api/bookings")
@SecurityRequirement(name = "bearerAuth")
public class BookingController {

    private final BookingService bookingService;

    public BookingController(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    @GetMapping
    public List<BookingResponse> list(
            @AuthenticationPrincipal JwtClaims claims,
            @RequestParam(required = false) String scope,
            @RequestParam(required = false) Long roomId,
            @RequestParam(required = false) BookingStatus status) {
        return bookingService.listBookings(claims, scope, roomId, status);
    }

    @GetMapping("/{id}")
    public BookingResponse getOne(@PathVariable Long id, @AuthenticationPrincipal JwtClaims claims) {
        return bookingService.getBooking(id, claims);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BookingResponse create(
            @Valid @RequestBody CreateBookingPayload payload,
            @AuthenticationPrincipal JwtClaims claims) {
        return bookingService.createBooking(new CreateBookingRequest(
                payload.roomId(),
                payload.title(),
                payload.notes(),
                payload.startTime(),
                payload.endTime(),
                payload.equipment()
        ), claims);
    }

    @PatchMapping("/{id}/status")
    public BookingResponse updateStatus(
            @PathVariable Long id,
            @Valid @RequestBody StatusUpdatePayload payload,
            @AuthenticationPrincipal JwtClaims claims) {
        return bookingService.updateStatus(id, payload.status(), claims);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id, @AuthenticationPrincipal JwtClaims claims) {
        bookingService.deleteBooking(id, claims);
    }

    public record CreateBookingPayload(
            @NotNull(message = "roomId is required") Long roomId,
            @NotBlank(message = "Booking title is required") @Size(max = 140) String title,
            @Size(max = 400) String notes,
            @NotNull(message = "startTime is required") Instant startTime,
            @NotNull(message = "endTime is required") Instant endTime,
            List<EquipmentAllocationRequest> equipment
    ) {
    }

    public record StatusUpdatePayload(@NotNull(message = "status is required") BookingStatus status) {
    }
}
