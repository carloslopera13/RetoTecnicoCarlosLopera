package co.andina.siniestros.domain.service;

import co.andina.siniestros.domain.exception.SiniestroSinCoberturaException;
import co.andina.siniestros.domain.model.Cobertura;
import co.andina.siniestros.domain.model.Liquidacion;
import co.andina.siniestros.domain.model.Poliza;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;

class CalculadoraLiquidacionTest {

    @Test
    void debeLiquidarPpdConDeducibleMinimo_cuandoEsS260002() {
        var resultado = CalculadoraLiquidacion.calcular(58_900_000L, 4_150_000L);

        assertThat(resultado).isEqualTo(new Liquidacion(Cobertura.PPD, 1_750_905L, 2_399_095L));
    }

    @Test
    void debeCubrirS260002_cuandoElAvisoLlegaDespuesDelFinDeVigencia() {
        var poliza = new Poliza("AU-100874", "CC", "71204339", LocalDate.of(2025, 11, 15), LocalDate.of(2026, 11, 14));

        var cubre = poliza.cubre(LocalDate.of(2026, 11, 12));

        assertThat(cubre).isTrue();
    }

    @Test
    void debeLanzarSinCobertura_cuandoEsS260003ConOcurrenciaAntesDeLaVigencia() {
        var poliza = new Poliza("AU-101502", "CC", "1037611204", LocalDate.of(2026, 8, 20), LocalDate.of(2027, 8, 19));

        var resultado = catchThrowable(() -> poliza.verificarCobertura(LocalDate.of(2026, 8, 18)));

        assertThat(resultado).isInstanceOf(SiniestroSinCoberturaException.class);
    }

    @Test
    void debeLiquidarPpd_cuandoEsS260004() {
        var resultado = CalculadoraLiquidacion.calcular(412_000_000L, 61_000_000L);

        assertThat(resultado).isEqualTo(new Liquidacion(Cobertura.PPD, 6_100_000L, 54_900_000L));
    }

    @Test
    void debeLiquidarPtdAunqueSeReportoPpd_cuandoEsS260005() {
        var resultado = CalculadoraLiquidacion.calcular(186_700_000L, 145_600_000L);

        assertThat(resultado).isEqualTo(new Liquidacion(Cobertura.PTD, 18_670_000L, 168_030_000L));
    }

    @Test
    void debeLiquidarPpdAunqueSeReportoPtd_cuandoEsS260006() {
        var resultado = CalculadoraLiquidacion.calcular(74_200_000L, 40_100_000L);

        assertThat(resultado).isEqualTo(new Liquidacion(Cobertura.PPD, 4_010_000L, 36_090_000L));
    }

    @Test
    void debePagarCero_cuandoEsS260008ConDeducibleMayorQueLaPerdida() {
        var resultado = CalculadoraLiquidacion.calcular(118_500_000L, 1_300_000L);

        assertThat(resultado).isEqualTo(new Liquidacion(Cobertura.PPD, 1_750_905L, 0L));
        assertThat(resultado.generaPago()).isFalse();
    }

    @ParameterizedTest
    @CsvSource({"75000000, PTD", "74999999, PPD"})
    void debeAplicarElUmbralDel75PorCiento_cuandoLaReparacionEstaEnElLimite(long reparacion, Cobertura esperada) {
        var resultado = CalculadoraLiquidacion.calcular(100_000_000L, reparacion);

        assertThat(resultado.coberturaAplicada()).isEqualTo(esperada);
    }

    @Test
    void debeRedondearElDeducibleHaciaArriba_cuandoElDiezPorCientoTieneMedioPeso() {
        var resultado = CalculadoraLiquidacion.calcular(100_000_000L, 20_000_005L);

        assertThat(resultado).isEqualTo(new Liquidacion(Cobertura.PPD, 2_000_001L, 18_000_004L));
        assertThat(resultado.generaPago()).isTrue();
    }

    @ParameterizedTest
    @CsvSource({"0, 1000", "1000, 0", "-1, 1000", "1000, -1"})
    void debeRechazarValores_cuandoNoSonPositivos(long valorComercial, long reparacion) {
        assertThatThrownBy(() -> CalculadoraLiquidacion.calcular(valorComercial, reparacion))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
