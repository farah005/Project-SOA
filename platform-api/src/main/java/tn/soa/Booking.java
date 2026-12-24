package tn.soa;

import io.quarkus.hibernate.orm.panache.PanacheEntityBase;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(uniqueConstraints = @UniqueConstraint(columnNames = {"owner", "idemKey"}))
public class Booking extends PanacheEntityBase {
    public enum Status {
        PENDING, RESERVING_FLIGHT, RESERVING_HOTEL, PAYMENT_PENDING, CONFIRMED, COMPENSATING, FAILED,
        CANCELLATION_PENDING, CANCELLED, CANCELLATION_FAILED, REQUIRES_RECONCILIATION
    }

    @Id public String id;
    @Version public Long version;
    public String owner;
    public String idemKey;
    @Column(length = 1000) public String request;
    @Enumerated(EnumType.STRING) @Column(length = 40) public Status status;
    public String flight;
    public Long roomId;
    public String account;
    public int travelers;
    public String repas;
    public LocalDate checkIn;
    public LocalDate checkOut;
    public BigDecimal flightAmount;
    public BigDecimal hotelAmount;
    public BigDecimal totalAmount;
    public String currency;
    public String error;
    public Instant createdAt;
    public Instant updatedAt;
}
