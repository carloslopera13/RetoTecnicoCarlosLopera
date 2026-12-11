package co.andina.siniestros.application.usecase;

import co.andina.siniestros.application.port.in.SolicitudLiquidacion;
import co.andina.siniestros.application.port.out.OrdenPagoRepositoryPort;
import co.andina.siniestros.application.port.out.PolizaRepositoryPort;
import co.andina.siniestros.application.port.out.SiniestroRepositoryPort;
import co.andina.siniestros.application.port.out.SolicitudIdempotenteRepositoryPort;
import co.andina.siniestros.application.port.out.TransaccionPort;
import co.andina.siniestros.application.port.out.VehiculoRepositoryPort;
import co.andina.siniestros.domain.exception.BeneficiarioNoCorrespondeException;
import co.andina.siniestros.domain.exception.ClaveIdempotenciaEnUsoException;
import co.andina.siniestros.domain.exception.PolizaNoEncontradaException;
import co.andina.siniestros.domain.exception.SiniestroNoEncontradoException;
import co.andina.siniestros.domain.exception.SiniestroSinCoberturaException;
import co.andina.siniestros.domain.exception.SiniestroYaLiquidadoException;
import co.andina.siniestros.domain.exception.SolicitudDuplicadaException;
import co.andina.siniestros.domain.exception.VehiculoNoAseguradoException;
import co.andina.siniestros.domain.model.Beneficiario;
import co.andina.siniestros.domain.model.Cobertura;
import co.andina.siniestros.domain.model.CuentaBancaria;
import co.andina.siniestros.domain.model.EstadoPago;
import co.andina.siniestros.domain.model.EstadoSiniestro;
import co.andina.siniestros.domain.model.Liquidacion;
import co.andina.siniestros.domain.model.OperacionIdempotente;
import co.andina.siniestros.domain.model.OrdenPago;
import co.andina.siniestros.domain.model.Poliza;
import co.andina.siniestros.domain.model.Siniestro;
import co.andina.siniestros.domain.model.SolicitudIdempotente;
import co.andina.siniestros.domain.model.Vehiculo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class LiquidarSiniestroServiceTest {

    private static final String REQUEST_ID = "portal-asesores-0001";
    private static final Beneficiario TALLER = new Beneficiario("NIT", "900123456", "Taller Diesel Andino S.A.S.");
    private static final Beneficiario TOMADOR = new Beneficiario("NIT", "900481226", "Transportes Andinos de Carga S.A.S.");
    private static final CuentaBancaria CUENTA = new CuentaBancaria("Bancolombia", "AHORROS", "05504821773019");
    private static final Poliza FLOTA = new Poliza("FL-200455", "NIT", "900481226",
            LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31));
    private static final Vehiculo TSZ640 = new Vehiculo("TSZ640", "FL-200455", 412_000_000L);
    private static final Vehiculo TSZ655 = new Vehiculo("TSZ655", "FL-200455", 186_700_000L);

    @Mock
    private SiniestroRepositoryPort siniestros;
    @Mock
    private VehiculoRepositoryPort vehiculos;
    @Mock
    private PolizaRepositoryPort polizas;
    @Mock
    private OrdenPagoRepositoryPort ordenesPago;
    @Mock
    private SolicitudIdempotenteRepositoryPort solicitudes;
    @Mock
    private TransaccionPort transaccion;

    private LiquidarSiniestroService servicio;

    @BeforeEach
    void configurar() {
        when(transaccion.ejecutar(any())).thenAnswer(invocacion -> invocacion.getArgument(0));
        when(solicitudes.buscar(REQUEST_ID)).thenReturn(Mono.empty());
        when(solicitudes.registrar(any())).thenReturn(Mono.empty());
        when(polizas.buscarPorNumero("FL-200455")).thenReturn(Mono.just(FLOTA));
        when(siniestros.marcarLiquidado(anyString(), any())).thenReturn(Mono.just(true));
        when(ordenesPago.registrar(any())).thenAnswer(invocacion -> Mono.just(invocacion.getArgument(0)));
        servicio = new LiquidarSiniestroService(siniestros, vehiculos, polizas, ordenesPago, solicitudes, transaccion);
    }

    @Test
    void debeLiquidarYDejarOrdenPendiente_cuandoElSiniestroEsLiquidable() {
        dadoSiniestro(avisado("S-26-0004", "TSZ640", LocalDate.of(2026, 10, 29), 61_000_000L), TSZ640);

        var resultado = servicio.liquidar(new SolicitudLiquidacion(REQUEST_ID, "S-26-0004", TALLER, CUENTA));

        StepVerifier.create(resultado)
                .assertNext(liquidado -> {
                    assertThat(liquidado.liquidacion()).isEqualTo(new Liquidacion(Cobertura.PPD, 6_100_000L, 54_900_000L));
                    assertThat(liquidado.estadoPago()).isEqualTo(EstadoPago.PENDIENTE);
                    assertThat(liquidado.ordenId()).isNull();
                    assertThat(liquidado.beneficiario()).isEqualTo(TALLER);
                    assertThat(liquidado.cuenta()).isEqualTo(CUENTA);
                })
                .verifyComplete();
        var orden = ArgumentCaptor.forClass(OrdenPago.class);
        verify(ordenesPago).registrar(orden.capture());
        assertThat(orden.getValue().valor()).isEqualTo(54_900_000L);
        assertThat(orden.getValue().referenciaExterna()).isEqualTo("S-26-0004");
    }

    @Test
    void debeLiquidarComoPerdidaTotal_cuandoElBeneficiarioEsElTomador() {
        dadoSiniestro(avisado("S-26-0005", "TSZ655", LocalDate.of(2026, 10, 30), 145_600_000L), TSZ655);

        var resultado = servicio.liquidar(new SolicitudLiquidacion(REQUEST_ID, "S-26-0005", TOMADOR, CUENTA));

        StepVerifier.create(resultado)
                .assertNext(liquidado -> assertThat(liquidado.liquidacion())
                        .isEqualTo(new Liquidacion(Cobertura.PTD, 18_670_000L, 168_030_000L)))
                .verifyComplete();
    }

    @Test
    void debeEmitirBeneficiarioNoCorresponde_cuandoEsPerdidaTotalYElBeneficiarioNoEsElTomador() {
        dadoSiniestro(avisado("S-26-0005", "TSZ655", LocalDate.of(2026, 10, 30), 145_600_000L), TSZ655);

        var resultado = servicio.liquidar(new SolicitudLiquidacion(REQUEST_ID, "S-26-0005", TALLER, CUENTA));

        StepVerifier.create(resultado).expectError(BeneficiarioNoCorrespondeException.class).verify();
        verify(siniestros, never()).marcarLiquidado(anyString(), any());
    }

    @Test
    void debeResponderNoAplicaSinOrden_cuandoElValorAPagarEsCero() {
        dadoSiniestro(avisado("S-26-0004", "TSZ640", LocalDate.of(2026, 10, 29), 1_300_000L), TSZ640);

        var resultado = servicio.liquidar(new SolicitudLiquidacion(REQUEST_ID, "S-26-0004", TALLER, CUENTA));

        StepVerifier.create(resultado)
                .assertNext(liquidado -> {
                    assertThat(liquidado.estadoPago()).isEqualTo(EstadoPago.NO_APLICA);
                    assertThat(liquidado.liquidacion().valorAPagar()).isZero();
                })
                .verifyComplete();
        verify(ordenesPago, never()).registrar(any());
    }

    @Test
    void debeEmitirNoEncontrado_cuandoElSiniestroNoExiste() {
        when(siniestros.buscarPorId("S-26-9999")).thenReturn(Mono.empty());

        var resultado = servicio.liquidar(new SolicitudLiquidacion(REQUEST_ID, "S-26-9999", TALLER, CUENTA));

        StepVerifier.create(resultado).expectError(SiniestroNoEncontradoException.class).verify();
    }

    @Test
    void debeEmitirYaLiquidado_cuandoElSiniestroYaEstaLiquidado() {
        var liquidado = new Siniestro("S-26-0001", "KLM482", "AU-100231", LocalDate.of(2026, 3, 14),
                LocalDate.of(2026, 3, 15), Cobertura.PPD, 9_800_000L, null, EstadoSiniestro.liquidado,
                Cobertura.PPD, 1_750_905L, 8_049_095L);
        when(siniestros.buscarPorId("S-26-0001")).thenReturn(Mono.just(liquidado));

        var resultado = servicio.liquidar(new SolicitudLiquidacion(REQUEST_ID, "S-26-0001", TALLER, CUENTA));

        StepVerifier.create(resultado).expectError(SiniestroYaLiquidadoException.class).verify();
        verify(vehiculos, never()).buscarPorPlaca(anyString());
    }

    @Test
    void debeEmitirYaLiquidado_cuandoLaActualizacionCondicionalNoAfectaFilas() {
        dadoSiniestro(avisado("S-26-0004", "TSZ640", LocalDate.of(2026, 10, 29), 61_000_000L), TSZ640);
        when(siniestros.marcarLiquidado(anyString(), any())).thenReturn(Mono.just(false));

        var resultado = servicio.liquidar(new SolicitudLiquidacion(REQUEST_ID, "S-26-0004", TALLER, CUENTA));

        StepVerifier.create(resultado).expectError(SiniestroYaLiquidadoException.class).verify();
        verify(ordenesPago, never()).registrar(any());
    }

    @Test
    void debeEmitirSinCobertura_cuandoLaOcurrenciaEstaFueraDeVigencia() {
        dadoSiniestro(avisado("S-26-0004", "TSZ640", LocalDate.of(2025, 12, 31), 61_000_000L), TSZ640);

        var resultado = servicio.liquidar(new SolicitudLiquidacion(REQUEST_ID, "S-26-0004", TALLER, CUENTA));

        StepVerifier.create(resultado).expectError(SiniestroSinCoberturaException.class).verify();
        verify(siniestros, never()).marcarLiquidado(anyString(), any());
    }

    @Test
    void debeEmitirVehiculoNoAsegurado_cuandoElVehiculoDelSiniestroNoExiste() {
        when(siniestros.buscarPorId("S-26-0004"))
                .thenReturn(Mono.just(avisado("S-26-0004", "TSZ640", LocalDate.of(2026, 10, 29), 61_000_000L)));
        when(vehiculos.buscarPorPlaca("TSZ640")).thenReturn(Mono.empty());

        var resultado = servicio.liquidar(new SolicitudLiquidacion(REQUEST_ID, "S-26-0004", TALLER, CUENTA));

        StepVerifier.create(resultado).expectError(VehiculoNoAseguradoException.class).verify();
    }

    @Test
    void debeEmitirPolizaNoEncontrada_cuandoLaPolizaDelSiniestroNoExiste() {
        dadoSiniestro(avisado("S-26-0004", "TSZ640", LocalDate.of(2026, 10, 29), 61_000_000L), TSZ640);
        when(polizas.buscarPorNumero("FL-200455")).thenReturn(Mono.empty());

        var resultado = servicio.liquidar(new SolicitudLiquidacion(REQUEST_ID, "S-26-0004", TALLER, CUENTA));

        StepVerifier.create(resultado).expectError(PolizaNoEncontradaException.class).verify();
    }

    @Test
    void debePropagarYaLiquidado_cuandoLaOrdenDePagoYaExiste() {
        dadoSiniestro(avisado("S-26-0004", "TSZ640", LocalDate.of(2026, 10, 29), 61_000_000L), TSZ640);
        doReturn(Mono.error(new SiniestroYaLiquidadoException("S-26-0004"))).when(ordenesPago).registrar(any());

        var resultado = servicio.liquidar(new SolicitudLiquidacion(REQUEST_ID, "S-26-0004", TALLER, CUENTA));

        StepVerifier.create(resultado).expectError(SiniestroYaLiquidadoException.class).verify();
    }

    private void dadoSiniestro(Siniestro siniestro, Vehiculo vehiculo) {
        when(siniestros.buscarPorId(siniestro.id())).thenReturn(Mono.just(siniestro));
        when(vehiculos.buscarPorPlaca(vehiculo.placa())).thenReturn(Mono.just(vehiculo));
    }

    private static Siniestro avisado(String id, String placa, LocalDate ocurrencia, long reparacion) {
        return new Siniestro(id, placa, "FL-200455", ocurrencia, ocurrencia, Cobertura.PPD, reparacion, null,
                EstadoSiniestro.avisado, null, null, null);
    }

    @Test
    void debeRegistrarLaClaveDeIdempotenciaDentroDeLaLiquidacion_cuandoLaSolicitudEsNueva() {
        dadoSiniestro(avisado("S-26-0004", "TSZ640", LocalDate.of(2026, 10, 29), 61_000_000L), TSZ640);

        var resultado = servicio.liquidar(new SolicitudLiquidacion(REQUEST_ID, "S-26-0004", TALLER, CUENTA));

        StepVerifier.create(resultado).expectNextCount(1).verifyComplete();
        verify(solicitudes).registrar(new SolicitudIdempotente(REQUEST_ID, OperacionIdempotente.LIQUIDACION, "S-26-0004"));
    }

    @Test
    void debeReconstruirLaRespuestaDesdeLaBaseSinLiquidarDeNuevo_cuandoEsUnReenvio() {
        when(solicitudes.buscar(REQUEST_ID))
                .thenReturn(Mono.just(new SolicitudIdempotente(REQUEST_ID, OperacionIdempotente.LIQUIDACION, "S-26-0004")));
        when(siniestros.buscarPorId("S-26-0004")).thenReturn(Mono.just(liquidado("S-26-0004", 6_100_000L, 54_900_000L)));
        when(ordenesPago.buscarPorSiniestro("S-26-0004")).thenReturn(Mono.just(new OrdenPago("S-26-0004", "S-26-0004",
                54_900_000L, TALLER, CUENTA, EstadoPago.REGISTRADA, "OP-0000001")));
        var otroBeneficiario = new Beneficiario("CC", "1", "Otro");

        var resultado = servicio.liquidar(new SolicitudLiquidacion(REQUEST_ID, "S-26-0004", otroBeneficiario, CUENTA));

        StepVerifier.create(resultado)
                .assertNext(reenvio -> {
                    assertThat(reenvio.liquidacion()).isEqualTo(new Liquidacion(Cobertura.PPD, 6_100_000L, 54_900_000L));
                    assertThat(reenvio.estadoPago()).isEqualTo(EstadoPago.REGISTRADA);
                    assertThat(reenvio.ordenId()).isEqualTo("OP-0000001");
                    assertThat(reenvio.beneficiario()).isEqualTo(TALLER);
                })
                .verifyComplete();
        verify(transaccion, never()).ejecutar(any());
        verify(siniestros, never()).marcarLiquidado(anyString(), any());
    }

    @Test
    void debeResponderNoAplicaConLosDatosDeLaSolicitud_cuandoEsReenvioDeUnaLiquidacionSinPago() {
        when(solicitudes.buscar(REQUEST_ID))
                .thenReturn(Mono.just(new SolicitudIdempotente(REQUEST_ID, OperacionIdempotente.LIQUIDACION, "S-26-0008")));
        when(siniestros.buscarPorId("S-26-0008")).thenReturn(Mono.just(liquidado("S-26-0008", 1_750_905L, 0L)));
        when(ordenesPago.buscarPorSiniestro("S-26-0008")).thenReturn(Mono.empty());

        var resultado = servicio.liquidar(new SolicitudLiquidacion(REQUEST_ID, "S-26-0008", TALLER, CUENTA));

        StepVerifier.create(resultado)
                .assertNext(reenvio -> {
                    assertThat(reenvio.estadoPago()).isEqualTo(EstadoPago.NO_APLICA);
                    assertThat(reenvio.beneficiario()).isEqualTo(TALLER);
                    assertThat(reenvio.ordenId()).isNull();
                })
                .verifyComplete();
    }

    @Test
    void debeEmitirClaveEnUso_cuandoLaXRequestIdPerteneceAOtroSiniestro() {
        when(solicitudes.buscar(REQUEST_ID))
                .thenReturn(Mono.just(new SolicitudIdempotente(REQUEST_ID, OperacionIdempotente.LIQUIDACION, "S-26-0005")));

        var resultado = servicio.liquidar(new SolicitudLiquidacion(REQUEST_ID, "S-26-0004", TALLER, CUENTA));

        StepVerifier.create(resultado).expectError(ClaveIdempotenciaEnUsoException.class).verify();
    }

    @Test
    void debeEmitirClaveEnUso_cuandoLaXRequestIdSeUsoEnUnAviso() {
        when(solicitudes.buscar(REQUEST_ID))
                .thenReturn(Mono.just(new SolicitudIdempotente(REQUEST_ID, OperacionIdempotente.AVISO, "S-26-0004")));

        var resultado = servicio.liquidar(new SolicitudLiquidacion(REQUEST_ID, "S-26-0004", TALLER, CUENTA));

        StepVerifier.create(resultado).expectError(ClaveIdempotenciaEnUsoException.class).verify();
    }

    @Test
    void debeEmitirNoEncontrado_cuandoElReenvioApuntaAUnSiniestroInexistente() {
        when(solicitudes.buscar(REQUEST_ID))
                .thenReturn(Mono.just(new SolicitudIdempotente(REQUEST_ID, OperacionIdempotente.LIQUIDACION, "S-26-0004")));
        when(siniestros.buscarPorId("S-26-0004")).thenReturn(Mono.empty());

        var resultado = servicio.liquidar(new SolicitudLiquidacion(REQUEST_ID, "S-26-0004", TALLER, CUENTA));

        StepVerifier.create(resultado).expectError(SiniestroNoEncontradoException.class).verify();
    }

    @Test
    void debeResponderComoReenvio_cuandoOtraSolicitudConLaMismaClaveGanaLaCarrera() {
        var previa = new SolicitudIdempotente(REQUEST_ID, OperacionIdempotente.LIQUIDACION, "S-26-0004");
        when(solicitudes.buscar(REQUEST_ID)).thenReturn(Mono.empty(), Mono.just(previa));
        when(solicitudes.registrar(any())).thenReturn(Mono.error(new SolicitudDuplicadaException()));
        when(siniestros.buscarPorId("S-26-0004")).thenReturn(Mono.just(liquidado("S-26-0004", 6_100_000L, 54_900_000L)));
        when(ordenesPago.buscarPorSiniestro("S-26-0004")).thenReturn(Mono.just(OrdenPago.pendiente("S-26-0004",
                54_900_000L, TALLER, CUENTA)));

        var resultado = servicio.liquidar(new SolicitudLiquidacion(REQUEST_ID, "S-26-0004", TALLER, CUENTA));

        StepVerifier.create(resultado)
                .assertNext(reenvio -> assertThat(reenvio.estadoPago()).isEqualTo(EstadoPago.PENDIENTE))
                .verifyComplete();
        verify(siniestros, never()).marcarLiquidado(anyString(), any());
    }

    @Test
    void debePropagarSolicitudDuplicada_cuandoLaClaveEnCarreraYaNoExiste() {
        when(solicitudes.registrar(any())).thenReturn(Mono.error(new SolicitudDuplicadaException()));

        var resultado = servicio.liquidar(new SolicitudLiquidacion(REQUEST_ID, "S-26-0004", TALLER, CUENTA));

        StepVerifier.create(resultado).expectError(SolicitudDuplicadaException.class).verify();
    }

    private static Siniestro liquidado(String id, long deducible, long valorAPagar) {
        return new Siniestro(id, "TSZ640", "FL-200455", LocalDate.of(2026, 10, 29), LocalDate.of(2026, 10, 29),
                Cobertura.PPD, 61_000_000L, null, EstadoSiniestro.liquidado, Cobertura.PPD, deducible, valorAPagar);
    }
}
