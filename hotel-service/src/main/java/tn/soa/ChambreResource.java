package tn.soa;

import io.quarkus.panache.common.Sort;
import jakarta.persistence.LockModeType;
import jakarta.transaction.Transactional;
import jakarta.validation.Valid;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.net.URI;
import java.util.List;

@Path("/chambres")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class ChambreResource {

    private Chambre trouver(Long id) {
        // verrou : évite que 2 réservations simultanées lisent le même stock
        Chambre c = Chambre.findById(id, LockModeType.PESSIMISTIC_WRITE);
        if (c == null) throw new NotFoundException("Chambre introuvable : " + id);
        return c;
    }

    @GET
    public List<Chambre> lister(@QueryParam("page") @DefaultValue("0") int page,
                                @QueryParam("size") @DefaultValue("5") int size) {
        return Chambre.findAll(Sort.by("id")).page(page, size).list();
    }

    @GET @Path("/{id}")
    public Chambre consulter(@PathParam("id") Long id) {
        Chambre c = Chambre.findById(id);
        if (c == null) throw new NotFoundException("Chambre introuvable : " + id);
        return c;
    }

    @POST @Transactional
    public Response creer(@Valid Chambre c) {
        c.id = null;
        c.persist();
        return Response.created(URI.create("/chambres/" + c.id)).entity(c).build();
    }

    @PUT @Path("/{id}") @Transactional
    public Chambre modifier(@PathParam("id") Long id, @Valid Chambre data) {
        Chambre c = trouver(id);
        c.type = data.type;
        c.capacite = data.capacite;
        c.nombreDispo = data.nombreDispo;
        c.hotel = data.hotel;
        c.ville = data.ville;
        c.etoiles = data.etoiles;
        c.prix = data.prix;
        return c;
    }

    @DELETE @Path("/{id}") @Transactional
    public Response supprimer(@PathParam("id") Long id) {
        trouver(id).delete();
        return Response.noContent().build();
    }

    @POST @Path("/{id}/reserver") @Transactional
    public Chambre reserver(@PathParam("id") Long id, @Valid Quantite q) {
        Chambre c = trouver(id);
        if (c.nombreDispo < q.nombre())
            throw new BadRequestException("Pas assez de chambres disponibles");
        c.nombreDispo -= q.nombre();
        return c;
    }

    @POST @Path("/{id}/liberer") @Transactional
    public Chambre liberer(@PathParam("id") Long id, @Valid Quantite q) {
        Chambre c = trouver(id);
        c.nombreDispo += q.nombre();
        return c;
    }
}