package co.andina.siniestros.infrastructure.adapter.out.tesoreria.dto;

import co.andina.siniestros.application.port.out.OrdenTesoreria;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public record OrdenTesoreriaResponse(
        @JsonProperty("orden_id") String ordenId,
        @JsonProperty("referencia_externa") String referenciaExterna,
        @JsonProperty("valor") long valor,
        @JsonProperty("estado") String estado) {

    public OrdenTesoreria aPuerto() {
        return new OrdenTesoreria(ordenId, referenciaExterna, valor, estado);
    }
}
