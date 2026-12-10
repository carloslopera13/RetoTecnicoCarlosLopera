package co.andina.siniestros.infrastructure.adapter.in.rest.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CuentaRequest(
        @NotBlank @Size(max = 100) String banco,
        @NotNull @Pattern(regexp = "^(AHORROS|CORRIENTE)$") String tipo,
        @NotNull @Pattern(regexp = "^[0-9]{6,20}$") String numero) {

    @Override
    public String toString() {
        return "CuentaRequest[banco=" + banco + ", tipo=" + tipo + "]";
    }
}
