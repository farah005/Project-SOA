package tn.soa;

import io.quarkus.hibernate.orm.panache.PanacheEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.validation.constraints.NotBlank;

@Entity
public class Compte extends PanacheEntity {   // fournit déjà "Long id"

    @NotBlank
    @Column(unique = true)
    public String numero;

    @jakarta.validation.constraints.NotNull @jakarta.validation.constraints.PositiveOrZero
    public java.math.BigDecimal solde = java.math.BigDecimal.ZERO;

    public String proprietaire;   // platform username allowed to pay with this account
}