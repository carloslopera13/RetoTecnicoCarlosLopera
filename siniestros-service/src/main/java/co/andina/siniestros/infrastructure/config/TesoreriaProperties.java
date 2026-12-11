package co.andina.siniestros.infrastructure.config;

import co.andina.siniestros.domain.model.PoliticaEnvioPagos;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

@Validated
@ConfigurationProperties("tesoreria")
public record TesoreriaProperties(
        @NotBlank String urlBase,
        @NotBlank String clientId,
        @NotBlank @Pattern(regexp = SIN_MARCADOR, message = "debe definirse con TESORERIA_CLIENT_SECRET") String clientSecret,
        @NotNull Duration timeoutConexion,
        @NotNull Duration timeoutRespuesta,
        @NotNull @Valid Despachador despachador) {

    static final String SIN_MARCADOR = "^(?!\\$\\{).*$";
    private static final int LLAMADAS_POR_INTENTO = 4;

    public record Despachador(int lote, Duration espaciado, int maxIntentos, Duration backoffInicial,
                              Duration backoffMaximo, @NotNull Duration plazoReclamo) {

        public PoliticaEnvioPagos aPolitica() {
            return new PoliticaEnvioPagos(lote, espaciado, maxIntentos, backoffInicial, backoffMaximo, plazoReclamo);
        }
    }

    @AssertTrue(message = "tesoreria.despachador.plazo-reclamo debe superar la duracion maxima de un intento "
            + "(token + GET + token + POST, cada una acotada por timeout-respuesta)")
    public boolean isPlazoReclamoSuficiente() {
        if (despachador == null || despachador.plazoReclamo() == null || timeoutRespuesta == null) {
            return true;
        }
        Duration duracionMaximaIntento = timeoutRespuesta.multipliedBy(LLAMADAS_POR_INTENTO);
        return despachador.plazoReclamo().compareTo(duracionMaximaIntento) > 0;
    }

    @Override
    public String toString() {
        return "TesoreriaProperties[urlBase=" + urlBase + ", clientId=" + clientId + ", timeoutConexion=" + timeoutConexion
                + ", timeoutRespuesta=" + timeoutRespuesta + ", despachador=" + despachador + "]";
    }
}
