package tn.soa;

import jakarta.validation.ConstraintViolationException;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;
import java.util.LinkedHashMap;
import java.util.Map;

/** RFC 9457 Problem Details for errors. */
public class Problems {
    static Response problem(int status, String detail, Object violations) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("type", "about:blank");
        body.put("title", Response.Status.fromStatusCode(status) == null ? "Error"
                : Response.Status.fromStatusCode(status).getReasonPhrase());
        body.put("status", status);
        body.put("detail", detail);
        if (violations != null) body.put("violations", violations);
        return Response.status(status).type("application/problem+json").entity(body).build();
    }

    @Provider
    public static class Web implements ExceptionMapper<WebApplicationException> {
        public Response toResponse(WebApplicationException e) {
            return problem(e.getResponse().getStatus(), e.getMessage(), null);
        }
    }

    @Provider
    public static class Invalid implements ExceptionMapper<ConstraintViolationException> {
        public Response toResponse(ConstraintViolationException e) {
            return problem(400, "Validation failed", e.getConstraintViolations().stream()
                    .map(v -> Map.of("field", v.getPropertyPath().toString(), "message", v.getMessage()))
                    .toList());
        }
    }
}
