package co.andina.siniestros.infrastructure.adapter.in.rest.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

public record LiquidacionRequest(@NotNull @Valid BeneficiarioRequest beneficiario, @NotNull @Valid CuentaRequest cuenta) {
}
