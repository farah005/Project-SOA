package tn.soa;

import jakarta.validation.constraints.Positive;

public record Operation(@Positive double montant) {}