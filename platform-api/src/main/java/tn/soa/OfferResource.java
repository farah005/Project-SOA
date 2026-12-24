package tn.soa;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.Response;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import org.eclipse.microprofile.rest.client.inject.RestClient;

/** Public search and indicative quotes. */
@Path("/api/v1")
@Produces("application/json")
@Consumes("application/json")
public class OfferResource {
    public record Offer(String flight, String origin, String destination, LocalDate departure,
                        Long roomId, String hotel, String roomType, BigDecimal total, String currency) {}
    public record QuoteRequest(@NotBlank String flight, @NotNull Long roomId, @Min(1) @Max(9) int travelers,
                               @NotNull @FutureOrPresent LocalDate checkIn, @NotNull LocalDate checkOut,
                               String repas) {}
    public record Quote(BigDecimal flightAmount, BigDecimal hotelAmount, BigDecimal totalAmount,
                        String currency, Instant expiresAt) {}

    private final FlightClient flights;
    private final HotelClient hotels;

    public OfferResource(@RestClient FlightClient flights, @RestClient HotelClient hotels) {
        this.flights = flights;
        this.hotels = hotels;
    }

    @GET @Path("/offers")
    public List<Offer> offers(@QueryParam("destination") @NotBlank String destination,
                              @QueryParam("date") LocalDate date,
                              @QueryParam("travelers") @DefaultValue("1") @Min(1) @Max(9) int travelers,
                              @QueryParam("nights") @DefaultValue("1") @Min(1) @Max(60) int nights,
                              @QueryParam("maxPrice") BigDecimal maxPrice,
                              @QueryParam("page") @DefaultValue("0") @Min(0) int page,
                              @QueryParam("size") @DefaultValue("20") @Min(1) @Max(100) int size) {
        try {
            var rooms = hotels.list(0, 200).stream()
                    .filter(r -> destination.equalsIgnoreCase(r.ville())
                            && r.nombreDispo() > 0 && r.capacite() >= travelers)
                    .toList();
            return flights.list().stream()
                    .filter(f -> destination.equalsIgnoreCase(f.destination()) && f.siegesDispo() >= travelers
                            && (date == null || date.equals(f.dateDepart())))
                    .flatMap(f -> rooms.stream().map(r -> new Offer(f.numero(), f.origine(), f.destination(),
                            f.dateDepart(), r.id(), r.hotel(), r.type(),
                            price(f.prix(), travelers).add(price(r.prix(), nights)), "TND")))
                    .filter(o -> maxPrice == null || o.total().compareTo(maxPrice) <= 0)
                    .sorted(Comparator.comparing(Offer::total))
                    .skip((long) page * size).limit(size).toList();
        } catch (WebApplicationException e) {
            throw new ServerErrorException("A provider returned an error", 502);
        } catch (RuntimeException e) {
            throw new ServerErrorException("A provider is unavailable", 503);
        }
    }

    @POST @Path("/quotes")
    public Response quote(@Valid @NotNull QuoteRequest q) {
        if (!q.checkOut().isAfter(q.checkIn())) throw new BadRequestException("checkOut must be after checkIn");
        try {
            var f = flights.get(q.flight());
            var r = hotels.get(q.roomId());
            if (f.siegesDispo() < q.travelers() || r.nombreDispo() < 1 || r.capacite() < q.travelers())
                throw new ClientErrorException("Not available", 409);
            BigDecimal flight = price(f.prix(), q.travelers());
            BigDecimal meal = q.repas() == null ? BigDecimal.ZERO : hotels.meals().get(q.repas());
            if (meal == null) throw new ClientErrorException("Unknown meal plan", 400);
            BigDecimal hotel = price(r.prix().add(price(meal, q.travelers())), ChronoUnit.DAYS.between(q.checkIn(), q.checkOut()));
            return Response.status(201).entity(new Quote(flight, hotel, flight.add(hotel), "TND",
                    Instant.now().plus(15, ChronoUnit.MINUTES))).build();
        } catch (ClientErrorException e) {
            throw e;
        } catch (WebApplicationException e) {
            if (e.getResponse().getStatus() == 404) throw new NotFoundException("Unknown flight or room");
            throw new ServerErrorException("A provider returned an error", 502);
        } catch (RuntimeException e) {
            throw new ServerErrorException("A provider is unavailable", 503);
        }
    }

    private static BigDecimal price(BigDecimal unit, long quantity) {
        return unit.multiply(BigDecimal.valueOf(quantity));
    }
}
