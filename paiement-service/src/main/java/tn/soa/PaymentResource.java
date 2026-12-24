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
@Path("/api/v1/payments")
@Produces("application/json")
@Consumes("application/json")
public class PaymentResource {

    @Entity(name = "Payment")
    public static class Payment extends PanacheEntityBase {
        @Id public String ref;
        public String compte;
        public BigDecimal montant;
        public boolean released;
    }

    public record Command(@NotBlank String compte, @NotBlank String client, @NotNull @Positive BigDecimal montant) {}

    @GET @Path("/{ref}")
    public Payment get(@PathParam("ref") String ref) {
        Payment r = Payment.findById(ref);
        if (r == null) throw new NotFoundException("Unknown reference");
        return r;
    }

    private static Compte compte(String numero) {
        return Compte.find("numero", numero).withLock(LockModeType.PESSIMISTIC_WRITE).firstResult();
    }

    @PUT @Path("/{ref}") @Transactional
    public Payment pay(@PathParam("ref") String ref, @Valid @NotNull Command c) {
        Compte a = compte(c.compte());
        if (a == null) throw new NotFoundException("Unknown account");
        if (!c.client().equals(a.proprietaire))
            throw new ClientErrorException("Account does not belong to this customer", 409);
        Payment p = Payment.findById(ref);
        if (p != null) {
            if (p.released || !c.compte().equals(p.compte) || c.montant().compareTo(p.montant) != 0)
                throw new ClientErrorException("Reference already used", 409);
            return p;
        }
        if (a.solde.compareTo(c.montant()) < 0) throw new ClientErrorException("Insufficient funds", 409);
        a.solde = a.solde.subtract(c.montant());
        p = new Payment();
        p.ref = ref; p.compte = a.numero; p.montant = c.montant();
        p.persist();
        return p;
    }

    /** Refund. Safe to repeat. */
    @DELETE @Path("/{ref}") @Transactional
    public void refund(@PathParam("ref") String ref) {
        Payment r = Payment.findById(ref, LockModeType.PESSIMISTIC_WRITE);
        if (r == null) {            // remember it, so that a late PUT cannot take anything
            r = new Payment();
            r.ref = ref;
            r.released = true;
            r.persist();
        } else if (!r.released) {
            Compte a = compte(r.compte);
            if (a == null) throw new ClientErrorException("Account no longer exists", 409);
            a.solde = a.solde.add(r.montant);
            r.released = true;
        }
    }
}
