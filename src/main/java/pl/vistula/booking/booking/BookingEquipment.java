package pl.vistula.booking.booking;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import pl.vistula.booking.equipment.Equipment;

@Entity
@Table(name = "cb_booking_equipment")
public class BookingEquipment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "booking_id", nullable = false)
    private Booking booking;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "equipment_id", nullable = false)
    private Equipment equipment;

    @Column(nullable = false)
    private Integer quantity;

    protected BookingEquipment() {
    }

    public BookingEquipment(Equipment equipment, Integer quantity) {
        this.equipment = equipment;
        this.quantity = quantity;
    }

    public Long getId() {
        return id;
    }

    public Booking getBooking() {
        return booking;
    }

    void setBooking(Booking booking) {
        this.booking = booking;
    }

    public Equipment getEquipment() {
        return equipment;
    }

    public Integer getQuantity() {
        return quantity;
    }
}
