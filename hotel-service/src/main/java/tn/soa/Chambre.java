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
}