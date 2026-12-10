package co.andina.siniestros.domain.model;

import co.andina.siniestros.domain.exception.FechaOcurrenciaFuturaException;
import co.andina.siniestros.domain.exception.SiniestroYaLiquidadoException;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.catchThrowable;

class ModeloDominioTest {

    private static final LocalDate HOY = LocalDate.of(2026, 11, 20);
    private static final AvisoSiniestro AVISO = new AvisoSiniestro("KLM482", HOY, Cobertura.PPD, 2_500_000L, "Golpe");

    @Test
    void debeGenerarIdConAnioYConsecutivo_cuandoSeAvisaUnSiniestro() {
        var id = Siniestro.generarId(HOY, 9L);

        assertThat(id).isEqualTo("S-26-0009");
    }

    @Test
    void debeUsarMasDigitos_cuandoElConsecutivoSuperaCuatroCifras() {
        var id = Siniestro.generarId(HOY, 12_345L);

        assertThat(id).isEqualTo("S-26-12345");
    }

    @Test
    void debeCrearSiniestroAvisado_cuandoSeAvisa() {
        var siniestro = Siniestro.avisar("S-26-0009", AVISO, "AU-100231", HOY);

        assertThat(siniestro.estado()).isEqualTo(EstadoSiniestro.avisado);
        assertThat(siniestro.polizaNumero()).isEqualTo("AU-100231");
        assertThat(siniestro.fechaAviso()).isEqualTo(HOY);
        assertThat(siniestro.coberturaAplicada()).isNull();
        assertThat(siniestro.valorAPagar()).isNull();
    }

    @Test
    void debePermitirLiquidar_cuandoEstaAvisado() {
        var siniestro = Siniestro.avisar("S-26-0009", AVISO, "AU-100231", HOY);

        assertThatCode(siniestro::verificarLiquidable).doesNotThrowAnyException();
    }

    @Test
    void debeLanzarYaLiquidado_cuandoElSiniestroEstaLiquidado() {
        var siniestro = new Siniestro("S-26-0001", "KLM482", "AU-100231", HOY, HOY, Cobertura.PPD, 9_800_000L,
                null, EstadoSiniestro.liquidado, Cobertura.PPD, 1_750_905L, 8_049_095L);

        var resultado = catchThrowable(siniestro::verificarLiquidable);

        assertThat(resultado).isInstanceOf(SiniestroYaLiquidadoException.class).hasMessageContaining("S-26-0001");
    }

    @Test
    void debeAceptarFechaDeHoy_cuandoSeVerificaQueNoSeaFutura() {
        assertThatCode(() -> AVISO.verificarFechaNoFutura(HOY)).doesNotThrowAnyException();
    }

    @Test
    void debeLanzarFechaFutura_cuandoLaOcurrenciaEsPosteriorAHoy() {
        var resultado = catchThrowable(() -> AVISO.verificarFechaNoFutura(HOY.minusDays(1)));

        assertThat(resultado).isInstanceOf(FechaOcurrenciaFuturaException.class);
    }

    @Test
    void debeCrearOrdenPendienteConReferenciaIgualAlSiniestro_cuandoSeGeneraPago() {
        var orden = OrdenPago.pendiente("S-26-0004", 54_900_000L, new Beneficiario("NIT", "900123456", "Taller"),
                new CuentaBancaria("Bancolombia", "AHORROS", "05504821773019"));

        assertThat(orden.referenciaExterna()).isEqualTo("S-26-0004");
        assertThat(orden.estado()).isEqualTo(EstadoPago.PENDIENTE);
    }

    @Test
    void debeOcultarDocumentoYCuenta_cuandoSeConviertenATexto() {
        var beneficiario = new Beneficiario("NIT", "900123456", "Taller Diesel");
        var cuenta = new CuentaBancaria("Bancolombia", "AHORROS", "05504821773019");

        var texto = beneficiario + " " + cuenta;

        assertThat(texto).contains("Taller Diesel", "Bancolombia").doesNotContain("900123456", "05504821773019");
    }

    @Test
    void debeUsarCoberturaAplicada_cuandoElSiniestroEstaLiquidado() {
        var resumen = new SiniestroResumen("S-26-0005", "TSZ655", HOY, Cobertura.PPD, Cobertura.PTD, 1L,
                EstadoSiniestro.liquidado);

        assertThat(resumen.cobertura()).isEqualTo(Cobertura.PTD);
    }

    @Test
    void debeUsarCoberturaReportada_cuandoNoHayCoberturaAplicada() {
        var resumen = new SiniestroResumen("S-26-0005", "TSZ655", HOY, Cobertura.PPD, null, null,
                EstadoSiniestro.avisado);

        assertThat(resumen.cobertura()).isEqualTo(Cobertura.PPD);
    }

    @Test
    void debeIndicarQueHayMas_cuandoLlegaUnaFilaDeExceso() {
        var consulta = new ConsultaSiniestros("FL-200455", HOY.minusDays(90), HOY, 0, 1);
        var filas = List.of(resumen("S-26-0005"), resumen("S-26-0004"));

        var pagina = PaginaSiniestros.de(consulta, filas);

        assertThat(pagina.hayMas()).isTrue();
        assertThat(pagina.siniestros()).extracting(SiniestroResumen::id).containsExactly("S-26-0005");
    }

    @Test
    void debeIndicarQueNoHayMas_cuandoLleganMenosFilasQueElTamano() {
        var consulta = new ConsultaSiniestros("FL-200455", HOY.minusDays(90), HOY, 0, 5);

        var pagina = PaginaSiniestros.de(consulta, List.of(resumen("S-26-0005")));

        assertThat(pagina.hayMas()).isFalse();
        assertThat(pagina.siniestros()).hasSize(1);
    }

    private static SiniestroResumen resumen(String id) {
        return new SiniestroResumen(id, "TSZ655", HOY, Cobertura.PPD, null, null, EstadoSiniestro.avisado);
    }
}
