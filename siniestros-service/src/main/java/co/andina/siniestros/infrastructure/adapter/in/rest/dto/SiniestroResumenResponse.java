package co.andina.siniestros.infrastructure.adapter.in.rest.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.LocalDate;

public record SiniestroResumenResponse(
        String id,
        String placa,
        LocalDate fechaOcurrencia,
        String cobertura,
        @JsonProperty("valor_a_pagar") Long valorAPagar,
        String estado) {
}
