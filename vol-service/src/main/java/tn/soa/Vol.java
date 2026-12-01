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
}