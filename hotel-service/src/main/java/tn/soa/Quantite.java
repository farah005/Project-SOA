package tn.soa;

import jakarta.validation.constraints.Min;

public record Quantite(@Min(1) int nombre) {}