package tn.soa;

import jakarta.annotation.security.RolesAllowed;
import jakarta.transaction.Transactional;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.Response;
import java.math.BigDecimal;
import java.net.URI;
import java.time.LocalDate;
import java.util.List;
import org.eclipse.microprofile.rest.client.inject.RestClient;

@Path("/api/v1/sejours")
@Produces("application/json")
@Consumes("application/json")
public class SejourResource {
    public record DemandePrix(@NotNull @FutureOrPresent LocalDate depart, @Min(1) @Max(9) int voyageurs,
                              List<String> options) {}
    public record Prix(BigDecimal vol, BigDecimal hotel, BigDecimal options, BigDecimal total,
                       String devise, LocalDate retour) {}

    private final FlightClient flights;
    private final HotelClient hotels;

    public SejourResource(@RestClient FlightClient flights, @RestClient HotelClient hotels) {
        this.flights = flights;
        this.hotels = hotels;
    }

    @GET
    public List<Sejour> rechercher(@QueryParam("destination") String destination,
                                   @QueryParam("nuits") Integer nuits) {
        return Sejour.<Sejour>listAll().stream()
                .filter(s -> destination == null || s.destination.equalsIgnoreCase(destination))
                .filter(s -> nuits == null || s.nuits == nuits)
                .toList();
    }

    @GET @Path("/{code}")
    public Sejour consulter(@PathParam("code") String code) {
        return trouver(code);
    }

    @POST @RolesAllowed("ADMIN") @Transactional
    public Response creer(@Valid @NotNull Sejour s) {
        if (s.disponibleAu.isBefore(s.disponibleDu)) throw new BadRequestException("Invalid availability period");
        if (s.options.values().stream().anyMatch(p -> p == null || p.signum() < 0))
            throw new BadRequestException("Option prices must be positive");
        if (Sejour.findById(s.code) != null) throw new ClientErrorException("Code already used", 409);
        s.persist();
        return Response.created(URI.create("/api/v1/sejours/" + s.code)).entity(s).build();
    }

    @POST @Path("/{code}/prix")
    public Prix prix(@PathParam("code") String code, @Valid @NotNull DemandePrix d) {
        Sejour s = trouver(code);
        BigDecimal options = supplement(s, d.depart(), d.voyageurs(), d.options());
        BigDecimal vol;
        BigDecimal hotel;
        try {
            vol = flights.get(s.vol).prix().multiply(BigDecimal.valueOf(d.voyageurs()));
            hotel = hotels.get(s.chambreId).prix().multiply(BigDecimal.valueOf(s.nuits));
        } catch (RuntimeException e) {
            throw new ServerErrorException("A provider cannot give its price", 503);
        }
        return new Prix(vol, hotel, options, vol.add(hotel).add(options), "TND", d.depart().plusDays(s.nuits));
    }

    static Sejour trouver(String code) {
        Sejour s = Sejour.findById(code);
        if (s == null) throw new NotFoundException("Unknown stay");
        return s;
    }

    /** Checks the business rules and returns the price of the chosen options. */
    static BigDecimal supplement(Sejour s, LocalDate depart, int voyageurs, List<String> choisies) {
        if (depart.isBefore(s.disponibleDu) || depart.isAfter(s.disponibleAu))
            throw new ClientErrorException("Stay not available on this date", 409);
        BigDecimal total = BigDecimal.ZERO;
        for (String o : choisies == null ? List.<String>of() : choisies.stream().distinct().toList()) {
            BigDecimal p = s.options.get(o);
            if (p == null) throw new BadRequestException("Unknown option: " + o);
            total = total.add(p.multiply(BigDecimal.valueOf(voyageurs)));
        }
        return total;
    }
}
