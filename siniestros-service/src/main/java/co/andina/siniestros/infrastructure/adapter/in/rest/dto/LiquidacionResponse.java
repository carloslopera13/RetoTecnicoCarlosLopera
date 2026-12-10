package co.andina.siniestros.infrastructure.adapter.in.rest.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record LiquidacionResponse(
        String siniestroId,
        String coberturaAplicada,
        long deducible,
        @JsonProperty("valor_a_pagar") long valorAPagar,
        String estadoPago,
        String ordenId,
        BeneficiarioResponse beneficiario,
        CuentaResponse cuenta) {
}
