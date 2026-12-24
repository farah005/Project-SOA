package tn.soa;

import jakarta.persistence.LockModeType;
import jakarta.transaction.Transactional;
import jakarta.validation.Valid;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.net.URI;
import java.util.List;

@Path("/vols")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class VolResource {

    private Vol trouver(String numero) {
        Vol v = Vol.find("numero", numero).withLock(LockModeType.PESSIMISTIC_WRITE).firstResult();
        if (v == null) throw new NotFoundException("Vol introuvable : " + numero);
        return v;
    }

    @GET
    public List<Vol> lister() { return Vol.listAll(); }

    @GET @Path("/{numero}")
    public Vol consulter(@PathParam("numero") String numero) {
        Vol v = Vol.find("numero", numero).firstResult();
        if (v == null) throw new NotFoundException("Vol introuvable : " + numero);
        return v;
    }

    @POST @Transactional
    public Response creer(@Valid Vol v) {
        if (Vol.count("numero", v.numero) > 0)
            throw new BadRequestException("Numéro de vol déjà utilisé");
        v.id = null;
        v.persist();
        return Response.created(URI.create("/vols/" + v.numero)).entity(v).build();
    }

    @PUT @Path("/{numero}") @Transactional
    public Vol modifier(@PathParam("numero") String numero, @Valid Vol data) {
        Vol v = trouver(numero);
        v.siegesDispo = data.siegesDispo;
        v.origine = data.origine;
        v.destination = data.destination;
        v.dateDepart = data.dateDepart;
        v.heureDepart = data.heureDepart;
        v.prix = data.prix;
        return v;
    }

    @DELETE @Path("/{numero}") @Transactional
    public Response supprimer(@PathParam("numero") String numero) {
        trouver(numero).delete();
        return Response.noContent().build();
    }

    @POST @Path("/{numero}/reserver") @Transactional
    public Vol reserver(@PathParam("numero") String numero, @Valid Quantite q) {
        Vol v = trouver(numero);
        if (v.siegesDispo < q.nombre())
            throw new BadRequestException("Pas assez de sièges disponibles");
        v.siegesDispo -= q.nombre();
        return v;
    }

    @POST @Path("/{numero}/liberer") @Transactional
    public Vol liberer(@PathParam("numero") String numero, @Valid Quantite q) {
        Vol v = trouver(numero);
        v.siegesDispo += q.nombre();
        return v;
    }
}