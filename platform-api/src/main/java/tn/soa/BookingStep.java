package tn.soa;

import io.quarkus.hibernate.orm.panache.PanacheEntity;
import jakarta.persistence.Entity;
import java.time.Instant;

@Entity
public class BookingStep extends PanacheEntity {
    public String bookingId;
    public String step;
    public String status;   // STARTED, SUCCEEDED, FAILED, COMPENSATED
    public Instant createdAt;
}
