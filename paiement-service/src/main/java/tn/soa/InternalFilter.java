package tn.soa;

import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerRequestFilter;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.Provider;
import org.eclipse.microprofile.config.inject.ConfigProperty;

/** Saga endpoints (/api/...) are reserved for the platform API. */
@Provider
public class InternalFilter implements ContainerRequestFilter {
    @ConfigProperty(name = "internal.token") String token;

    @Override
    public void filter(ContainerRequestContext ctx) {
        String path = ctx.getUriInfo().getPath();
        if ((path.startsWith("/api/") || path.startsWith("api/"))
                && !token.equals(ctx.getHeaderString("X-Internal-Token")))
            ctx.abortWith(Response.status(401).build());
    }
}
