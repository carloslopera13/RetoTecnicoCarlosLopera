package co.andina.siniestros.application.usecase;

import co.andina.siniestros.application.port.out.OrdenPagoRepositoryPort;
import co.andina.siniestros.application.port.out.OrdenTesoreria;
import co.andina.siniestros.application.port.out.ResultadoEnvio;
import co.andina.siniestros.application.port.out.SolicitudOrdenPago;
import co.andina.siniestros.application.port.out.TesoreriaPort;
import co.andina.siniestros.domain.model.Beneficiario;
import co.andina.siniestros.domain.model.CuentaBancaria;
import co.andina.siniestros.domain.model.EstadoPago;
import co.andina.siniestros.domain.model.OrdenPago;
import co.andina.siniestros.domain.model.OrdenPagoEnvio;
import co.andina.siniestros.domain.model.PoliticaEnvioPagos;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith({MockitoExtension.class, OutputCaptureExtension.class})
@MockitoSettings(strictness = Strictness.LENIENT)
class EnviarOrdenesPagoServiceTest {

    private static final ZoneId BOGOTA = ZoneId.of("America/Bogota");
    private static final Clock RELOJ = Clock.fixed(ZonedDateTime.of(2026, 11, 30, 10, 0, 0, 0, BOGOTA).toInstant(), BOGOTA);
    private static final LocalDateTime AHORA = LocalDateTime.now(RELOJ);
    private static final PoliticaEnvioPagos POLITICA = new PoliticaEnvioPagos(10, Duration.ofMillis(100), 8,
            Duration.ofSeconds(10), Duration.ofSeconds(120), Duration.ofSeconds(60));
    private static final Beneficiario TALLER = new Beneficiario("NIT", "900123456", "Taller Diesel Andino S.A.S.");
    private static final CuentaBancaria CUENTA = new CuentaBancaria("Bancolombia", "AHORROS", "05504821773019");
    private static final long ID = 7L;

    @Mock
    private OrdenPagoRepositoryPort ordenes;
    @Mock
    private TesoreriaPort tesoreria;

    private EnviarOrdenesPagoService servicio;

    @BeforeEach
    void configurar() {
        when(ordenes.reclamar(any(), any())).thenReturn(Mono.just(true));
        when(ordenes.finalizar(anyLong(), any(), any(), any())).thenReturn(Mono.empty());
        when(ordenes.reprogramar(anyLong(), any(), any())).thenReturn(Mono.empty());
        servicio = new EnviarOrdenesPagoService(ordenes, tesoreria, POLITICA, RELOJ);
    }

    @Test
    void debeMarcarRegistradaSinConsultar_cuandoEsElPrimerIntentoYLaTesoreriaResponde201() {
        var orden = envio(0);
        dadasPendientes(orden);
        when(tesoreria.registrarOrden(any())).thenReturn(Mono.just(new ResultadoEnvio.Registrada("OP-1")));

        var resultado = servicio.despacharPendientes();

        StepVerifier.create(resultado).verifyComplete();
        verify(ordenes).buscarPendientes(AHORA, 10);
        verify(ordenes).reclamar(orden, AHORA.plusSeconds(60));
        verify(tesoreria).registrarOrden(SolicitudOrdenPago.de(orden.orden()));
        verify(tesoreria, never()).buscarPorReferencia(anyString());
        verify(ordenes).finalizar(ID, EstadoPago.REGISTRADA, "OP-1", null);
    }

    @Test
    void debeMarcarRechazada_cuandoLaTesoreriaResponde400() {
        dadasPendientes(envio(0));
        when(tesoreria.registrarOrden(any())).thenReturn(Mono.just(new ResultadoEnvio.Rechazada("HTTP 400")));

        var resultado = servicio.despacharPendientes();

        StepVerifier.create(resultado).verifyComplete();
        verify(ordenes).finalizar(ID, EstadoPago.RECHAZADA, null, "HTTP 400");
    }

    @Test
    void debeReprogramarDeInmediato_cuandoLaTesoreriaResponde401() {
        dadasPendientes(envio(0));
        when(tesoreria.registrarOrden(any())).thenReturn(Mono.just(new ResultadoEnvio.NoAutorizada()));

        var resultado = servicio.despacharPendientes();

        StepVerifier.create(resultado).verifyComplete();
        verify(ordenes).reprogramar(eq(ID), eq(AHORA), anyString());
        verify(ordenes, never()).finalizar(anyLong(), any(), any(), any());
    }

    @Test
    void debeReprogramarSegunRetryAfter_cuandoLaTesoreriaResponde429() {
        dadasPendientes(envio(0));
        when(tesoreria.registrarOrden(any())).thenReturn(Mono.just(new ResultadoEnvio.Limitada(Duration.ofSeconds(7))));

        var resultado = servicio.despacharPendientes();

        StepVerifier.create(resultado).verifyComplete();
        verify(ordenes).reprogramar(eq(ID), eq(AHORA.plusSeconds(7)), anyString());
    }

    @ParameterizedTest
    @CsvSource({"0, 10, 60", "1, 20, 60", "2, 40, 60", "3, 80, 80", "4, 120, 120", "5, 120, 120"})
    void debeReclamarConPlazoYReprogramarConBackoff_cuandoElResultadoEsIncierto(int intentosPrevios, long segundos,
                                                                                 long segundosReclamo) {
        dadasPendientes(envio(intentosPrevios));
        when(tesoreria.buscarPorReferencia("S-26-0004")).thenReturn(Mono.just(List.of()));
        when(tesoreria.registrarOrden(any())).thenReturn(Mono.just(new ResultadoEnvio.Incierta("HTTP 504")));

        var resultado = servicio.despacharPendientes();

        StepVerifier.create(resultado).verifyComplete();
        verify(ordenes).reclamar(any(), eq(AHORA.plusSeconds(segundosReclamo)));
        verify(ordenes).reprogramar(ID, AHORA.plusSeconds(segundos), "HTTP 504");
    }

    @Test
    void debeConsultarAntesDeReenviarYNoHacerPost_cuandoLaOrdenYaExisteEnLaTesoreria() {
        dadasPendientes(envio(1));
        when(tesoreria.buscarPorReferencia("S-26-0004")).thenReturn(Mono.just(List.of(ordenTesoreria("OP-9"))));

        var resultado = servicio.despacharPendientes();

        StepVerifier.create(resultado).verifyComplete();
        verify(ordenes).finalizar(ID, EstadoPago.REGISTRADA, "OP-9", null);
        verify(tesoreria, never()).registrarOrden(any());
    }

    @Test
    void debeTomarLaPrimeraYAdvertirDuplicado_cuandoLaTesoreriaTieneDosOrdenes(CapturedOutput salida) {
        dadasPendientes(envio(2));
        when(tesoreria.buscarPorReferencia("S-26-0004"))
                .thenReturn(Mono.just(List.of(ordenTesoreria("OP-3"), ordenTesoreria("OP-4"))));

        var resultado = servicio.despacharPendientes();

        StepVerifier.create(resultado).verifyComplete();
        verify(ordenes).finalizar(ID, EstadoPago.REGISTRADA, "OP-3", null);
        verify(tesoreria, never()).registrarOrden(any());
        assertThat(salida.getAll()).contains("duplicado detectado en tesoreria para S-26-0004")
                .doesNotContain("900123456", "05504821773019");
    }

    @Test
    void debeReenviar_cuandoLaConsultaPreviaNoEncuentraLaOrden() {
        dadasPendientes(envio(1));
        when(tesoreria.buscarPorReferencia("S-26-0004")).thenReturn(Mono.just(List.of()));
        when(tesoreria.registrarOrden(any())).thenReturn(Mono.just(new ResultadoEnvio.Registrada("OP-2")));

        var resultado = servicio.despacharPendientes();

        StepVerifier.create(resultado).verifyComplete();
        verify(ordenes).finalizar(ID, EstadoPago.REGISTRADA, "OP-2", null);
    }

    @Test
    void debeReprogramarSinHacerPost_cuandoLaConsultaPreviaFalla() {
        dadasPendientes(envio(1));
        when(tesoreria.buscarPorReferencia("S-26-0004")).thenReturn(Mono.error(new IllegalStateException("caida")));

        var resultado = servicio.despacharPendientes();

        StepVerifier.create(resultado).verifyComplete();
        verify(ordenes).reprogramar(eq(ID), eq(AHORA.plusSeconds(20)), anyString());
        verify(tesoreria, never()).registrarOrden(any());
    }

    @Test
    void debeMarcarFallidaSinPost_cuandoSeAgotanLosIntentosYLaConsultaFinalNoEncuentraOrden() {
        dadasPendientes(envio(8));
        when(tesoreria.buscarPorReferencia("S-26-0004")).thenReturn(Mono.just(List.of()));

        var resultado = servicio.despacharPendientes();

        StepVerifier.create(resultado).verifyComplete();
        verify(ordenes).finalizar(eq(ID), eq(EstadoPago.FALLIDA), isNull(), anyString());
        verify(tesoreria, never()).registrarOrden(any());
    }

    @Test
    void debeMarcarRegistrada_cuandoSeAgotanLosIntentosYLaConsultaFinalEncuentraOrden() {
        dadasPendientes(envio(8));
        when(tesoreria.buscarPorReferencia("S-26-0004")).thenReturn(Mono.just(List.of(ordenTesoreria("OP-5"))));

        var resultado = servicio.despacharPendientes();

        StepVerifier.create(resultado).verifyComplete();
        verify(ordenes).finalizar(ID, EstadoPago.REGISTRADA, "OP-5", null);
    }

    @Test
    void debeSaltarLaOrden_cuandoOtroCicloLaReclamoPrimero() {
        dadasPendientes(envio(0));
        when(ordenes.reclamar(any(), any())).thenReturn(Mono.just(false));

        var resultado = servicio.despacharPendientes();

        StepVerifier.create(resultado).verifyComplete();
        verifyNoInteractions(tesoreria);
        verify(ordenes, never()).finalizar(anyLong(), any(), any(), any());
    }

    @Test
    void debeContinuarConLaSiguienteOrden_cuandoUnaOrdenFallaDeFormaInesperada() {
        var fallida = new OrdenPagoEnvio(1L, orden(), 0, 0L);
        var correcta = envio(0);
        when(ordenes.buscarPendientes(any(), anyInt())).thenReturn(Flux.just(fallida, correcta));
        when(ordenes.reclamar(eq(fallida), any())).thenReturn(Mono.error(new IllegalStateException("bd caida")));
        when(tesoreria.registrarOrden(any())).thenReturn(Mono.just(new ResultadoEnvio.Registrada("OP-1")));

        var resultado = servicio.despacharPendientes();

        StepVerifier.create(resultado).verifyComplete();
        verify(ordenes).finalizar(ID, EstadoPago.REGISTRADA, "OP-1", null);
    }

    @Test
    void debeEspaciarLasOrdenesCienMilisegundos_cuandoHayVariasPendientes() {
        dadasPendientes(envio(0), new OrdenPagoEnvio(8L, orden(), 0, 0L));
        when(tesoreria.registrarOrden(any())).thenReturn(Mono.just(new ResultadoEnvio.Registrada("OP-1")));

        StepVerifier.withVirtualTime(() -> servicio.despacharPendientes())
                .expectSubscription()
                .then(() -> verify(tesoreria, times(1)).registrarOrden(any()))
                .thenAwait(Duration.ofMillis(99))
                .then(() -> verify(tesoreria, times(1)).registrarOrden(any()))
                .thenAwait(Duration.ofMillis(1))
                .then(() -> verify(tesoreria, times(2)).registrarOrden(any()))
                .thenAwait(Duration.ofMillis(100))
                .verifyComplete();
    }

    @Test
    void debeCompletarSinLlamarALaTesoreria_cuandoNoHayOrdenesPendientes() {
        when(ordenes.buscarPendientes(any(), anyInt())).thenReturn(Flux.empty());

        var resultado = servicio.despacharPendientes();

        StepVerifier.create(resultado).verifyComplete();
        verifyNoInteractions(tesoreria);
    }

    private void dadasPendientes(OrdenPagoEnvio... pendientes) {
        when(ordenes.buscarPendientes(any(), anyInt())).thenReturn(Flux.just(pendientes));
    }

    private static OrdenPagoEnvio envio(int intentos) {
        return new OrdenPagoEnvio(ID, orden(), intentos, 3L);
    }

    private static OrdenPago orden() {
        return OrdenPago.pendiente("S-26-0004", 54_900_000L, TALLER, CUENTA);
    }

    private static OrdenTesoreria ordenTesoreria(String ordenId) {
        return new OrdenTesoreria(ordenId, "S-26-0004", 54_900_000L, "REGISTRADA");
    }
}
