package co.andina.siniestros.infrastructure.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

class TesoreriaPropertiesTest {

    @ParameterizedTest
    @CsvSource(nullValues = "null", value = {
            "2, 12, 60, true",
            "2, 12, 49, true",
            "2, 12, 48, false",
            "2, 12, 45, false",
            "0, 12, 48, false",
            "2, 12, 30, false",
            "null, 12, 49, true",
            "null, 12, 48, false",
            "2, null, 60, true",
            "2, 12, null, true"})
    void debeExigirQueElPlazoDeReclamoSupereCuatroVecesElTimeoutDeRespuesta_cuandoSeValidanLasPropiedades(
            Long conexion, Long respuesta, Long plazo, boolean esperado) {
        var propiedades = new TesoreriaProperties("http://localhost:8090", "cliente", "secreto", segundos(conexion),
                segundos(respuesta), new TesoreriaProperties.Despachador(10, Duration.ofMillis(100), 8,
                Duration.ofSeconds(10), Duration.ofSeconds(120), segundos(plazo)));

        var resultado = propiedades.isPlazoReclamoSuficiente();

        assertThat(resultado).isEqualTo(esperado);
    }

    @ParameterizedTest
    @CsvSource({"secreto-real, true", "'${TESORERIA_CLIENT_SECRET}', false"})
    void debeRechazarElMarcadorSinResolver_cuandoSeValidaElSecreto(String secreto, boolean esperado) {
        var resultado = secreto.matches(TesoreriaProperties.SIN_MARCADOR);

        assertThat(resultado).isEqualTo(esperado);
    }

    @Test
    void debeConsiderarSuficiente_cuandoNoHayDespachadorConfigurado() {
        var propiedades = new TesoreriaProperties("http://localhost:8090", "cliente", "secreto", Duration.ofSeconds(2),
                Duration.ofSeconds(12), null);

        var resultado = propiedades.isPlazoReclamoSuficiente();

        assertThat(resultado).isTrue();
    }

    private static Duration segundos(Long valor) {
        return valor == null ? null : Duration.ofSeconds(valor);
    }
}
