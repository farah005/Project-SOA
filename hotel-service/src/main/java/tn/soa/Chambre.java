package tn.soa;

import io.quarkus.hibernate.orm.panache.PanacheEntity;
import jakarta.persistence.Entity;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

@Entity
public class Chambre extends PanacheEntity {
    @NotBlank
    public String type;          // SINGLE, DOUBLE, SUITE...
    @Min(1)
    public int capacite;
    @Min(0)
    public int nombreDispo;
    public String hotel;
    public String ville;
    public Integer etoiles;       // 3, 4 or 5
    @jakarta.validation.constraints.NotNull @jakarta.validation.constraints.PositiveOrZero
    public java.math.BigDecimal prix = java.math.BigDecimal.ZERO;   // per night
}