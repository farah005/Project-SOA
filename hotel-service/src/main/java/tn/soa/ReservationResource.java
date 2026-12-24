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
@Path("/api/v1/hotel-reservations")
@Produces("application/json")
@Consumes("application/json")
public class ReservationResource {

    @Entity(name = "HotelReservation")
    public static class HotelReservation extends PanacheEntityBase {
        @Id public String ref;
        public Long chambreId;
        public int voyageurs;
        public String repas;
        public BigDecimal prixUnitaire;
        public boolean released;
    }

    public record Command(@NotNull Long chambreId, @Min(1) int voyageurs, String repas) {}

    @GET @Path("/{ref}")
    public HotelReservation get(@PathParam("ref") String ref) {
        HotelReservation r = HotelReservation.findById(ref);
        if (r == null) throw new NotFoundException("Unknown reference");
        return r;
    }

    @PUT @Path("/{ref}") @Transactional
    public HotelReservation reserve(@PathParam("ref") String ref, @Valid @NotNull Command c) {
        Chambre ch = Chambre.findById(c.chambreId(), LockModeType.PESSIMISTIC_WRITE);
        if (ch == null) throw new NotFoundException("Unknown room");
        String repas = c.repas() == null ? "SANS" : c.repas();
        BigDecimal supplement = RepasResource.PRIX.get(repas);
        if (supplement == null) throw new BadRequestException("Unknown meal plan");
        HotelReservation r = HotelReservation.findById(ref);
        if (r != null) {
            if (r.released || !c.chambreId().equals(r.chambreId) || c.voyageurs() != r.voyageurs
                    || !repas.equals(r.repas))
                throw new ClientErrorException("Reference already used", 409);
            return r;
        }
        if (c.voyageurs() > ch.capacite) throw new ClientErrorException("Room capacity exceeded", 409);
        if (ch.nombreDispo < 1) throw new ClientErrorException("No room available", 409);
        ch.nombreDispo -= 1;
        r = new HotelReservation();
        r.ref = ref; r.chambreId = ch.id; r.voyageurs = c.voyageurs(); r.repas = repas;
        r.prixUnitaire = ch.prix.add(supplement.multiply(BigDecimal.valueOf(c.voyageurs())));
        r.persist();
        return r;
    }

    @DELETE @Path("/{ref}") @Transactional
    public void release(@PathParam("ref") String ref) {
        HotelReservation r = HotelReservation.findById(ref, LockModeType.PESSIMISTIC_WRITE);
        if (r == null) {            // remember it, so that a late PUT cannot take anything
            r = new HotelReservation();
            r.ref = ref;
            r.released = true;
            r.persist();
        } else if (!r.released) {
            Chambre ch = Chambre.findById(r.chambreId, LockModeType.PESSIMISTIC_WRITE);
            if (ch != null) ch.nombreDispo += 1;
            r.released = true;
        }
    }
}
