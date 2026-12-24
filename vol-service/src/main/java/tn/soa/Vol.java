package tn.soa;

import io.quarkus.hibernate.orm.panache.PanacheEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

@Entity
public class Vol extends PanacheEntity {
    @NotBlank
    @Column(unique = true)
    public String numero;
    @Min(0)
    public int siegesDispo;
    public String origine;
    public String destination;
    public java.time.LocalDate dateDepart;
    public java.time.LocalTime heureDepart;
    @jakarta.validation.constraints.NotNull @jakarta.validation.constraints.PositiveOrZero
    public java.math.BigDecimal prix = java.math.BigDecimal.ZERO;
}