package tn.soa;

import io.quarkus.hibernate.orm.panache.PanacheEntityBase;
import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

@Entity
public class Sejour extends PanacheEntityBase {
    @Id @NotBlank public String code;
    @NotBlank public String titre;
    @NotBlank public String destination;
    @Min(1) @Max(60) public int nuits;
    @NotNull public LocalDate disponibleDu;
    @NotNull public LocalDate disponibleAu;
    @Column(length = 1000) public String prestations;
    @Column(length = 1000) public String conditions;
    @NotBlank public String vol;
    @NotNull public Long chambreId;
    /** option name -> price per traveler */
    @ElementCollection(fetch = FetchType.EAGER)
    public Map<String, BigDecimal> options = new HashMap<>();
}
