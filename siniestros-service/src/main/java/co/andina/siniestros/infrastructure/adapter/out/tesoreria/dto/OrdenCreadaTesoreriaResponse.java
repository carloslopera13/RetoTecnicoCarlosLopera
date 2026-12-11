package co.andina.siniestros.infrastructure.adapter.out.tesoreria.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public record OrdenCreadaTesoreriaResponse(
        @JsonProperty("orden_id") String ordenId,
        @JsonProperty("estado") String estado) {
}
