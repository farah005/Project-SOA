package tn.soa;

import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import java.math.BigDecimal;
import java.util.Map;

/** Meal plans: supplement per traveler and per night. */
@Path("/chambres/repas")
public class RepasResource {
    static final Map<String, BigDecimal> PRIX = Map.of(
            "SANS", BigDecimal.ZERO,
            "PETIT_DEJEUNER", BigDecimal.valueOf(20),
            "DEMI_PENSION", BigDecimal.valueOf(50),
            "PENSION_COMPLETE", BigDecimal.valueOf(80));

    @GET
    public Map<String, BigDecimal> liste() {
        return PRIX;
    }
}
