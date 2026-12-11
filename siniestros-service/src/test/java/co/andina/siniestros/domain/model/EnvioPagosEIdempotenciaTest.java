package co.andina.siniestros.domain.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

class EnvioPagosEIdempotenciaTest {

    private static final PoliticaEnvioPagos POLITICA = new PoliticaEnvioPagos(10, Duration.ofMillis(100), 8,
            Duration.ofSeconds(10), Duration.ofSeconds(120), Duration.ofSeconds(60));

    @ParameterizedTest
    @CsvSource({"0, 10", "1, 10", "2, 20", "3, 40", "4, 80", "5, 120", "6, 120", "40, 120"})
    void debeDuplicarLaEsperaHastaElTope_cuandoAumentanLosIntentos(int intento, long segundosEsperados) {
        var espera = POLITICA.esperaTras(intento);

        assertThat(espera).isEqualTo(Duration.ofSeconds(segundosEsperados));
    }

    @ParameterizedTest
    @CsvSource({"7, false", "8, true", "9, true"})
    void debeIndicarAgotamiento_cuandoLosIntentosPreviosAlcanzanElMaximo(int intentosPrevios, boolean agotada) {
        var resultado = POLITICA.agotada(intentosPrevios);

        assertThat(resultado).isEqualTo(agotada);
    }

    @ParameterizedTest
    @CsvSource({"0, false, 1", "3, true, 4"})
    void debeCalcularElSiguienteIntento_cuandoLaOrdenTieneIntentosPrevios(int intentos, boolean conPrevios, int siguiente) {
        var envio = new OrdenPagoEnvio(1L, null, intentos, 0L);

        var resultado = new Object[] {envio.tieneIntentosPrevios(), envio.siguienteIntento()};

        assertThat(resultado).containsExactly(conPrevios, siguiente);
    }

    @ParameterizedTest
    @CsvSource({"LIQUIDACION, S-26-0004, true", "LIQUIDACION, S-26-0005, false", "AVISO, S-26-0004, false"})
    void debeCorresponderSoloALaMismaOperacionYSiniestro_cuandoSeComparaUnaSolicitudPrevia(
            OperacionIdempotente operacion, String siniestroId, boolean esperado) {
        var previa = new SolicitudIdempotente("req-1", OperacionIdempotente.LIQUIDACION, "S-26-0004");

        var resultado = previa.correspondeA(operacion, siniestroId);

        assertThat(resultado).isEqualTo(esperado);
    }

    @Test
    void debeConstruirLaLiquidacion_cuandoElSiniestroEstaLiquidado() {
        var siniestro = new Siniestro("S-26-0001", "KLM482", "AU-100231", null, null, Cobertura.PPD, 9_800_000L, null,
                EstadoSiniestro.liquidado, Cobertura.PPD, 1_750_905L, 8_049_095L);

        var liquidacion = siniestro.liquidacion();

        assertThat(liquidacion).isEqualTo(new Liquidacion(Cobertura.PPD, 1_750_905L, 8_049_095L));
    }

    @ParameterizedTest
    @CsvSource({"1, 60", "3, 60", "4, 80", "5, 120"})
    void debeReclamarPorElMayorEntreElBackoffYElPlazo_cuandoSeReclamaUnaOrden(int intento, long segundosEsperados) {
        var plazo = POLITICA.reclamoTras(intento);

        assertThat(plazo).isEqualTo(Duration.ofSeconds(segundosEsperados));
    }
}
