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

@RegisterRestClient(configKey = "vol")
@ClientHeaderParam(name = "X-Internal-Token", value = "${internal.token}")
@Path("/")
@Produces("application/json")
@Consumes("application/json")
public interface FlightClient {
    record Flight(String numero, int siegesDispo, String origine, String destination,
                  java.time.LocalDate dateDepart, BigDecimal prix) {}
    record Command(String numero, int nombre) {}
    record Reserved(BigDecimal prixUnitaire) {}

    @GET @Path("vols")
    @Retry(maxRetries = 2, retryOn = ProcessingException.class)
    List<Flight> list();

    @GET @Path("vols/{numero}")
    @Retry(maxRetries = 2, retryOn = ProcessingException.class)
    Flight get(@PathParam("numero") String numero);

    @PUT @Path("api/v1/flight-reservations/{ref}")
    @CircuitBreaker(requestVolumeThreshold = 8, failureRatio = 0.5, delay = 5000, failOn = ProcessingException.class)
    @Bulkhead(20)
    Reserved reserve(@PathParam("ref") String ref, Command command);

    @DELETE @Path("api/v1/flight-reservations/{ref}")
    @CircuitBreaker(requestVolumeThreshold = 8, failureRatio = 0.5, delay = 5000, failOn = ProcessingException.class)
    @Bulkhead(20)
    void release(@PathParam("ref") String ref);
}
