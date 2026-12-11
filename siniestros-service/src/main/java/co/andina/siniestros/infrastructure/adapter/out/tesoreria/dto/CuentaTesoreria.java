package co.andina.siniestros.infrastructure.adapter.out.tesoreria.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record CuentaTesoreria(
        @JsonProperty("banco") String banco,
        @JsonProperty("tipo") String tipo,
        @JsonProperty("numero") String numero) {

    @Override
    public String toString() {
        return "CuentaTesoreria[banco=" + banco + ", tipo=" + tipo + "]";
    }
}
