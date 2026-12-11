package co.andina.siniestros.infrastructure.adapter.out.tesoreria.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public record TokenTesoreriaResponse(
        @JsonProperty("access_token") String accessToken,
        @JsonProperty("token_type") String tokenType,
        @JsonProperty("expires_in") long expiresIn) {

    @Override
    public String toString() {
        return "TokenTesoreriaResponse[tokenType=" + tokenType + ", expiresIn=" + expiresIn + "]";
    }
}
