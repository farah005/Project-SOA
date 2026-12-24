package tn.soa;

import io.quarkus.security.Authenticated;
import io.quarkus.security.identity.SecurityIdentity;
import jakarta.annotation.security.RolesAllowed;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.Response;
import java.net.URI;
import java.time.LocalDate;
import java.util.List;

@Path("/api/v1/bookings")
@Produces("application/json")
@Consumes("application/json")
@Authenticated
public class BookingResource {
    public record Request(@NotBlank String flight, @NotNull Long roomId, @NotBlank String account,
                          @Min(1) @Max(9) int travelers,
                          @NotNull @FutureOrPresent LocalDate checkIn, @NotNull LocalDate checkOut,
                          String sejour, List<String> options, String repas) {
        @AssertTrue(message = "checkOut must be after checkIn")
        public boolean isStayValid() {
            return checkIn == null || checkOut == null || checkOut.isAfter(checkIn);
        }
    }

    private final BookingService service;
    private final SecurityIdentity identity;

    public BookingResource(BookingService service, SecurityIdentity identity) {
        this.service = service;
        this.identity = identity;
    }

    @POST
    public Response create(@HeaderParam("Idempotency-Key") @NotBlank @Size(max = 100) String key,
                           @Valid @NotNull Request request) {
        Booking b = service.create(identity.getPrincipal().getName(), key, request);
        int code = switch (b.status) {
            case CONFIRMED, CANCELLED -> 201;
            case FAILED -> 409;
            default -> 202;
        };
        return Response.status(code).location(URI.create("/api/v1/bookings/" + b.id)).entity(b).build();
    }

    @GET
    public List<Booking> mine(@QueryParam("page") @DefaultValue("0") @Min(0) int page,
                              @QueryParam("size") @DefaultValue("20") @Min(1) @Max(100) int size) {
        var query = identity.hasRole("ADMIN")
                ? Booking.<Booking>find("order by createdAt desc")
                : Booking.<Booking>find("owner = ?1 order by createdAt desc", identity.getPrincipal().getName());
        return query.page(page, size).list();
    }

    /** Someone else's booking is reported as absent, so ids cannot be probed. */
    @GET @Path("/{id}")
    public Booking get(@PathParam("id") String id) {
        Booking b = Booking.findById(id);
        if (b == null || !(identity.hasRole("ADMIN") || b.owner.equals(identity.getPrincipal().getName())))
            throw new NotFoundException("Unknown booking");
        return b;
    }

    @POST @Path("/{id}/cancellation") @Consumes("*/*")
    public Response cancel(@PathParam("id") String id) {
        Booking b = service.cancel(get(id));
        return Response.status(b.status == Booking.Status.CANCELLED ? 200 : 202).entity(b).build();
    }

    @GET @Path("/{id}/steps") @RolesAllowed("ADMIN")
    public List<BookingStep> steps(@PathParam("id") String id) {
        return BookingStep.list("bookingId = ?1 order by id", id);
    }
}
