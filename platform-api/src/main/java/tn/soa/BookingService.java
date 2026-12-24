package tn.soa;

import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.scheduler.Scheduled;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.ws.rs.ClientErrorException;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;
import org.eclipse.microprofile.rest.client.inject.RestClient;
import org.jboss.logging.Logger;
import tn.soa.Booking.Status;

/** Saga orchestrator. It owns the booking lifecycle, never the inventory or the money. */
@ApplicationScoped
public class BookingService {
    private static final Logger LOG = Logger.getLogger(BookingService.class);

    private final EntityManager em;
    private final FlightClient flights;
    private final HotelClient hotels;
    private final PaymentClient payments;

    public BookingService(EntityManager em, @RestClient FlightClient flights,
                          @RestClient HotelClient hotels, @RestClient PaymentClient payments) {
        this.em = em;
        this.flights = flights;
        this.hotels = hotels;
        this.payments = payments;
    }

    public Booking create(String owner, String key, BookingResource.Request q) {
        Booking old = tx(() -> Booking.<Booking>find("owner = ?1 and idemKey = ?2", owner, key).firstResult());
        if (old != null) {
            if (!old.request.equals(q.toString()))
                throw new ClientErrorException("Idempotency-Key already used for another request", 409);
            return old;
        }
        // optional stay from the catalogue: its rules are checked before anything is reserved
        BigDecimal supplement = tx(() -> supplement(q));
        Booking b = new Booking();
        b.id = UUID.randomUUID().toString();
        b.owner = owner;
        b.idemKey = key;
        b.request = q.toString();
        b.flight = q.flight();
        b.roomId = q.roomId();
        b.account = q.account();
        b.travelers = q.travelers();
        b.repas = q.repas();
        b.checkIn = q.checkIn();
        b.checkOut = q.checkOut();
        b.currency = "TND";
        b.createdAt = Instant.now();
        try {
            b = save(b, Status.PENDING);   // durable before any remote side effect
        } catch (RuntimeException e) {
            throw new ClientErrorException("This Idempotency-Key is already being processed", 409);
        }

        String step = "FLIGHT";
        try {
            b = save(b, Status.RESERVING_FLIGHT);
            step(b, step, "STARTED");
            var f = flights.reserve(b.id, new FlightClient.Command(b.flight, b.travelers));
            b.flightAmount = f.prixUnitaire().multiply(BigDecimal.valueOf(b.travelers));
            step(b, step, "SUCCEEDED");

            step = "HOTEL";
            b = save(b, Status.RESERVING_HOTEL);
            step(b, step, "STARTED");
            var h = hotels.reserve(b.id, new HotelClient.Command(b.roomId, b.travelers, b.repas));
            b.hotelAmount = h.prixUnitaire()
                    .multiply(BigDecimal.valueOf(ChronoUnit.DAYS.between(b.checkIn, b.checkOut)));
            b.totalAmount = b.flightAmount.add(b.hotelAmount).add(supplement);
            step(b, step, "SUCCEEDED");

            step = "PAYMENT";
            b = save(b, Status.PAYMENT_PENDING);
            step(b, step, "STARTED");
            if (b.totalAmount.signum() > 0)
                payments.reserve(b.id, new PaymentClient.Command(b.account, b.owner, b.totalAmount));
            step(b, step, "SUCCEEDED");
            return save(b, Status.CONFIRMED);
        } catch (RuntimeException e) {
            LOG.warnf("booking %s failed at %s: %s", b.id, step, e.getMessage());
            step(b, step, "FAILED");
            b.error = step + " step failed";
            b = save(b, Status.COMPENSATING);
            return save(b, compensate(b) ? Status.FAILED : Status.REQUIRES_RECONCILIATION);
        }
    }

    private BigDecimal supplement(BookingResource.Request q) {
        if (q.sejour() == null) return BigDecimal.ZERO;
        Sejour s = SejourResource.trouver(q.sejour());
        if (!s.vol.equals(q.flight()) || !s.chambreId.equals(q.roomId())
                || ChronoUnit.DAYS.between(q.checkIn(), q.checkOut()) != s.nuits)
            throw new ClientErrorException("Flight, room or duration does not match the stay", 409);
        return SejourResource.supplement(s, q.checkIn(), q.travelers(), q.options());
    }

    public Booking cancel(Booking b) {
        if (b.status == Status.CANCELLED) return b;
        if (b.status != Status.CONFIRMED && b.status != Status.CANCELLATION_FAILED)
            throw new ClientErrorException("Booking cannot be cancelled in state " + b.status, 409);
        if (!b.checkIn.isAfter(LocalDate.now()))
            throw new ClientErrorException("Cancellation is closed from the check-in date", 409);
        b = save(b, Status.CANCELLATION_PENDING);   // @Version rejects a concurrent cancel
        return save(b, compensate(b) ? Status.CANCELLED : Status.CANCELLATION_FAILED);
    }

    /** Refund, then release hotel and flight. Every call is safe to repeat. */
    private boolean compensate(Booking b) {
        String id = b.id;
        boolean ok = undo(b, "PAYMENT", () -> payments.release(id));
        ok &= undo(b, "HOTEL", () -> hotels.release(id));
        ok &= undo(b, "FLIGHT", () -> flights.release(id));
        return ok;
    }

    private boolean undo(Booking b, String step, Runnable action) {
        try {
            action.run();
            step(b, step, "COMPENSATED");
            return true;
        } catch (RuntimeException e) {
            LOG.errorf("booking %s: release of %s failed: %s", b.id, step, e.getMessage());
            return false;
        }
    }

    /** Finishes bookings left unresolved by an outage or a crash. */
    @Scheduled(every = "30s", concurrentExecution = Scheduled.ConcurrentExecution.SKIP)
    public void reconcile() {
        Instant stale = Instant.now().minus(Duration.ofMinutes(1));
        List<Booking> list = tx(() -> Booking.<Booking>list("status in ?1 or (status in ?2 and updatedAt < ?3)",
                List.of(Status.REQUIRES_RECONCILIATION, Status.CANCELLATION_FAILED),
                List.of(Status.PENDING, Status.RESERVING_FLIGHT, Status.RESERVING_HOTEL,
                        Status.PAYMENT_PENDING, Status.COMPENSATING, Status.CANCELLATION_PENDING),
                stale));
        for (Booking b : list) {
            boolean cancelling = b.status == Status.CANCELLATION_FAILED
                    || b.status == Status.CANCELLATION_PENDING;
            try {
                if (compensate(b)) save(b, cancelling ? Status.CANCELLED : Status.FAILED);
            } catch (RuntimeException e) {
                LOG.warnf("reconciliation of %s postponed: %s", b.id, e.getMessage());
            }
        }
    }

    private Booking save(Booking b, Status status) {
        b.status = status;
        b.updatedAt = Instant.now();
        Booking current = b;
        return tx(() -> em.merge(current));
    }

    private void step(Booking b, String name, String status) {
        QuarkusTransaction.requiringNew().run(() -> {
            BookingStep s = new BookingStep();
            s.bookingId = b.id;
            s.step = name;
            s.status = status;
            s.createdAt = Instant.now();
            s.persist();
        });
    }

    private <T> T tx(Supplier<T> work) {
        return QuarkusTransaction.requiringNew().call(work::get);
    }
}
