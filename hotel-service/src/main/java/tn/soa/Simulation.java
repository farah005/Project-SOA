package tn.soa;

import jakarta.ws.rs.*;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerRequestFilter;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.Provider;

/** Demo only: makes this partner refuse, answer slowly or be unavailable. */
@Path("/simulation")
@Provider
public class Simulation implements ContainerRequestFilter {
    public enum Mode { NORMAL, REFUS, LENT, INDISPONIBLE }

    private static volatile Mode mode = Mode.NORMAL;

    @PUT @Path("/{mode}")
    public String choose(@PathParam("mode") String value) {
        try {
            mode = Mode.valueOf(value.toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Unknown mode");
        }
        return mode.name();
    }

    @Override
    public void filter(ContainerRequestContext ctx) {
        // only new reservations are affected, so that releases still work
        if (!ctx.getMethod().equals("PUT") || !ctx.getUriInfo().getPath().contains("api/v1/")) return;
        if (mode == Mode.REFUS) ctx.abortWith(Response.status(409).build());
        if (mode == Mode.INDISPONIBLE) ctx.abortWith(Response.status(503).build());
        if (mode == Mode.LENT) {
            try {
                Thread.sleep(5000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }
}
