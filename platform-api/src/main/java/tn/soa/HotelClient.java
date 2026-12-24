package tn.soa;

import jakarta.ws.rs.*;
import jakarta.ws.rs.ProcessingException;
import java.math.BigDecimal;
import java.util.List;
import org.eclipse.microprofile.faulttolerance.Bulkhead;
import org.eclipse.microprofile.faulttolerance.CircuitBreaker;
import org.eclipse.microprofile.faulttolerance.Retry;
import org.eclipse.microprofile.rest.client.annotation.ClientHeaderParam;
import org.eclipse.microprofile.rest.client.inject.RegisterRestClient;

@RegisterRestClient(configKey = "hotel")
@ClientHeaderParam(name = "X-Internal-Token", value = "${internal.token}")
@Path("/")
@Produces("application/json")
@Consumes("application/json")
public interface HotelClient {
    record Room(Long id, String type, int capacite, int nombreDispo, String hotel, String ville,
                BigDecimal prix) {}
    record Command(Long chambreId, int voyageurs, String repas) {}
    record Reserved(BigDecimal prixUnitaire) {}

    @GET @Path("chambres")
    @Retry(maxRetries = 2, retryOn = ProcessingException.class)
    List<Room> list(@QueryParam("page") int page, @QueryParam("size") int size);

    @GET @Path("chambres/repas")
    java.util.Map<String, BigDecimal> meals();

    @GET @Path("chambres/{id}")
    @Retry(maxRetries = 2, retryOn = ProcessingException.class)
    Room get(@PathParam("id") Long id);

    @PUT @Path("api/v1/hotel-reservations/{ref}")
    @CircuitBreaker(requestVolumeThreshold = 8, failureRatio = 0.5, delay = 5000, failOn = ProcessingException.class)
    @Bulkhead(20)
    Reserved reserve(@PathParam("ref") String ref, Command command);

    @DELETE @Path("api/v1/hotel-reservations/{ref}")
    @CircuitBreaker(requestVolumeThreshold = 8, failureRatio = 0.5, delay = 5000, failOn = ProcessingException.class)
    @Bulkhead(20)
    void release(@PathParam("ref") String ref);
}
