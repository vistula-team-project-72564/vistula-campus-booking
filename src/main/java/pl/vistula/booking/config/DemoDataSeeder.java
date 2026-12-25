package pl.vistula.booking.config;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import pl.vistula.booking.booking.Booking;
import pl.vistula.booking.booking.BookingEquipment;
import pl.vistula.booking.booking.BookingRepository;
import pl.vistula.booking.booking.BookingStatus;
import pl.vistula.booking.equipment.Equipment;
import pl.vistula.booking.equipment.EquipmentRepository;
import pl.vistula.booking.room.Room;
import pl.vistula.booking.room.RoomRepository;
import pl.vistula.booking.user.AppUser;
import pl.vistula.booking.user.AppUserRepository;
import pl.vistula.booking.user.Role;

@Component
public class DemoDataSeeder implements ApplicationRunner {

    private final AppUserRepository userRepository;
    private final RoomRepository roomRepository;
    private final EquipmentRepository equipmentRepository;
    private final BookingRepository bookingRepository;
    private final PasswordEncoder passwordEncoder;

    public DemoDataSeeder(
            AppUserRepository userRepository,
            RoomRepository roomRepository,
            EquipmentRepository equipmentRepository,
            BookingRepository bookingRepository,
            PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.roomRepository = roomRepository;
        this.equipmentRepository = equipmentRepository;
        this.bookingRepository = bookingRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        AppUser s74378 = ensureUser("student74378", "demo74378", "Moemen (Student 74378)", "74378", Role.STUDENT);
        AppUser s72564 = ensureUser("student72564", "demo72564", "Partner (Student 72564)", "72564", Role.STUDENT);
        ensureUser("admin", "admin2026", "Vistula Campus Coordinator", "STAFF-01", Role.ADMIN);

        if (bookingRepository.count() > 0) {
            return;
        }

        List<Room> rooms = roomRepository.findAll();
        List<Equipment> equip = equipmentRepository.findAll();
        if (rooms.size() < 3 || equip.size() < 3) {
            return;
        }

        Instant tomorrowNine = Instant.now().truncatedTo(ChronoUnit.DAYS).plus(1, ChronoUnit.DAYS).plus(9, ChronoUnit.HOURS);

        Booking b1 = new Booking(
                s74378, rooms.get(0),
                "Spring Boot Architecture Workshop",
                "Project group rehearsal and projector setup",
                tomorrowNine, tomorrowNine.plus(2, ChronoUnit.HOURS),
                BookingStatus.APPROVED
        );
        b1.addEquipment(new BookingEquipment(equip.get(0), 1));
        b1.addEquipment(new BookingEquipment(equip.get(1), 2));

        Booking b2 = new Booking(
                s72564, rooms.get(1),
                "SQL Analytics & Query Tuning Session",
                "Team code review for PostgreSQL indexes",
                tomorrowNine.plus(3, ChronoUnit.HOURS), tomorrowNine.plus(5, ChronoUnit.HOURS),
                BookingStatus.APPROVED
        );
        b2.addEquipment(new BookingEquipment(equip.get(2), 1));

        Booking b3 = new Booking(
                s74378, rooms.get(2),
                "Semester Project Defence Prep",
                "Dry run for final Q&A",
                tomorrowNine.plus(25, ChronoUnit.HOURS), tomorrowNine.plus(27, ChronoUnit.HOURS),
                BookingStatus.PENDING
        );
        b3.addEquipment(new BookingEquipment(equip.get(3), 2));

        Booking b4 = new Booking(
                s72564, rooms.get(0),
                "UI Accessibility & Testing Review",
                "Checking keyboard navigation and contrast",
                tomorrowNine.plus(29, ChronoUnit.HOURS), tomorrowNine.plus(31, ChronoUnit.HOURS),
                BookingStatus.PENDING
        );
        b4.addEquipment(new BookingEquipment(equip.get(0), 1));

        bookingRepository.saveAll(List.of(b1, b2, b3, b4));
    }

    private AppUser ensureUser(String username, String rawPassword, String fullName, String studentId, Role role) {
        return userRepository.findByUsernameIgnoreCase(username)
                .orElseGet(() -> userRepository.save(
                        new AppUser(username, passwordEncoder.encode(rawPassword), fullName, studentId, role)
                ));
    }
}
