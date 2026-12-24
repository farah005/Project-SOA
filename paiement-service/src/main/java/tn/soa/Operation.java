package tn.soa;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;

public record Operation(@NotNull @Positive BigDecimal montant) {}
