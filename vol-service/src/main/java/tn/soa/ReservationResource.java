package tn.soa;

import io.quarkus.hibernate.orm.panache.PanacheEntityBase;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.LockModeType;
import jakarta.transaction.Transactional;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import jakarta.ws.rs.*;
import java.math.BigDecimal;

/** Idempotent reservation resource: the reference is chosen by the caller. */
@Path("/api/v1/flight-reservations")
@Produces("application/json")
@Consumes("application/json")
public class ReservationResource {

    @Entity(name = "FlightReservation")
    public static class FlightReservation extends PanacheEntityBase {
        @Id public String ref;
        public String numero;
        public int nombre;
        public BigDecimal prixUnitaire;
        public boolean released;
    }

    public record Command(@NotBlank String numero, @Min(1) int nombre) {}

    @GET @Path("/{ref}")
    public FlightReservation get(@PathParam("ref") String ref) {
        FlightReservation r = FlightReservation.findById(ref);
        if (r == null) throw new NotFoundException("Unknown reference");
        return r;
    }

    @PUT @Path("/{ref}") @Transactional
    public FlightReservation reserve(@PathParam("ref") String ref, @Valid @NotNull Command c) {
        Vol v = Vol.find("numero", c.numero()).withLock(LockModeType.PESSIMISTIC_WRITE).firstResult();
        if (v == null) throw new NotFoundException("Unknown flight");
        FlightReservation r = FlightReservation.findById(ref);
        if (r != null) {
            if (r.released || !c.numero().equals(r.numero) || c.nombre() != r.nombre)
                throw new ClientErrorException("Reference already used", 409);
            return r;
        }
        if (v.siegesDispo < c.nombre()) throw new ClientErrorException("Not enough seats", 409);
        v.siegesDispo -= c.nombre();
        r = new FlightReservation();
        r.ref = ref; r.numero = v.numero; r.nombre = c.nombre(); r.prixUnitaire = v.prix;
        r.persist();
        return r;
    }

    @DELETE @Path("/{ref}") @Transactional
    public void release(@PathParam("ref") String ref) {
        FlightReservation r = FlightReservation.findById(ref, LockModeType.PESSIMISTIC_WRITE);
        if (r == null) {            // remember it, so that a late PUT cannot take anything
            r = new FlightReservation();
            r.ref = ref;
            r.released = true;
            r.persist();
        } else if (!r.released) {
            Vol v = Vol.find("numero", r.numero).withLock(LockModeType.PESSIMISTIC_WRITE).firstResult();
            if (v != null) v.siegesDispo += r.nombre;
            r.released = true;
        }
    }
}
