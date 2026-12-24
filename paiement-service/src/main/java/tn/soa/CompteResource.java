package tn.soa;

import jakarta.transaction.Transactional;
import jakarta.validation.Valid;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.net.URI;
import java.util.List;

@Path("/comptes")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class CompteResource {

    private Compte trouver(String numero) {
        Compte c = Compte.find("numero", numero).firstResult();
        if (c == null) throw new NotFoundException("Compte introuvable : " + numero);
        return c;
    }

    private Compte verrouiller(String numero) {
        Compte c = Compte.find("numero", numero)
                .withLock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE).firstResult();
        if (c == null) throw new NotFoundException("Compte introuvable : " + numero);
        return c;
    }

    @GET
    public List<Compte> lister() {
        return Compte.listAll();
    }

    @GET @Path("/{numero}")
    public Compte consulter(@PathParam("numero") String numero) {
        return trouver(numero);
    }

    @POST @Transactional
    public Response creer(@Valid Compte c) {
        if (Compte.count("numero", c.numero) > 0)
            throw new BadRequestException("Numéro déjà utilisé");
        c.id = null;
        c.persist();
        return Response.created(URI.create("/comptes/" + c.numero)).entity(c).build();
    }

    @PUT @Path("/{numero}") @Transactional
    public Compte modifier(@PathParam("numero") String numero, @Valid Compte data) {
        Compte c = verrouiller(numero);
        c.solde = data.solde;
        c.proprietaire = data.proprietaire;
        return c;                       // modification auto sauvegardée à la fin de la transaction
    }

    @DELETE @Path("/{numero}") @Transactional
    public Response supprimer(@PathParam("numero") String numero) {
        trouver(numero).delete();
        return Response.noContent().build();
    }

    @POST @Path("/{numero}/depot") @Transactional
    public Compte depot(@PathParam("numero") String numero, @Valid Operation op) {
        Compte c = verrouiller(numero);
        c.solde = c.solde.add(op.montant());
        return c;
    }

    @POST @Path("/{numero}/retrait") @Transactional
    public Compte retrait(@PathParam("numero") String numero, @Valid Operation op) {
        Compte c = verrouiller(numero);
        if (c.solde.compareTo(op.montant()) < 0)
            throw new BadRequestException("Solde insuffisant");
        c.solde = c.solde.subtract(op.montant());
        return c;
    }
}