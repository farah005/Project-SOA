package tn.soa;

import io.quarkus.hibernate.orm.panache.PanacheEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

@Entity
public class Compte extends PanacheEntity {   // fournit déjà "Long id"

    @NotBlank
    @Column(unique = true)
    public String numero;

    @Min(0)
    public double solde;
}