package co.andina.siniestros.infrastructure.adapter.out.tesoreria.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record BeneficiarioTesoreria(
        @JsonProperty("tipo_documento") String tipoDocumento,
        @JsonProperty("numero_documento") String numeroDocumento,
        @JsonProperty("nombre") String nombre) {

    @Override
    public String toString() {
        return "BeneficiarioTesoreria[tipoDocumento=" + tipoDocumento + ", nombre=" + nombre + "]";
    }
}
