package co.andina.siniestros.infrastructure.adapter.in.rest.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record BeneficiarioRequest(
        @NotNull @Pattern(regexp = "^(CC|CE|NIT|PA)$") String tipoDocumento,
        @NotNull @Pattern(regexp = "^[0-9]{5,15}$") String numeroDocumento,
        @NotBlank @Size(max = 200) String nombre) {

    @Override
    public String toString() {
        return "BeneficiarioRequest[tipoDocumento=" + tipoDocumento + ", nombre=" + nombre + "]";
    }
}
