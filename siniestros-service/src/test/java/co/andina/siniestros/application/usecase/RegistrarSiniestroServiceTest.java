package co.andina.siniestros.application.usecase;

import co.andina.siniestros.application.port.out.PolizaRepositoryPort;
import co.andina.siniestros.application.port.out.SiniestroRepositoryPort;
import co.andina.siniestros.application.port.out.SolicitudIdempotenteRepositoryPort;
import co.andina.siniestros.application.port.out.TransaccionPort;
import co.andina.siniestros.application.port.out.VehiculoRepositoryPort;
import co.andina.siniestros.domain.exception.ClaveIdempotenciaEnUsoException;
import co.andina.siniestros.domain.exception.FechaOcurrenciaFuturaException;
import co.andina.siniestros.domain.exception.PolizaNoEncontradaException;
import co.andina.siniestros.domain.exception.SiniestroNoEncontradoException;
import co.andina.siniestros.domain.exception.SiniestroSinCoberturaException;
import co.andina.siniestros.domain.exception.SolicitudDuplicadaException;
import co.andina.siniestros.domain.exception.VehiculoNoAseguradoException;
import co.andina.siniestros.domain.model.AvisoSiniestro;
import co.andina.siniestros.domain.model.Cobertura;
import co.andina.siniestros.domain.model.EstadoSiniestro;
import co.andina.siniestros.domain.model.OperacionIdempotente;
import co.andina.siniestros.domain.model.Poliza;
import co.andina.siniestros.domain.model.Siniestro;
import co.andina.siniestros.domain.model.SolicitudIdempotente;
import co.andina.siniestros.domain.model.Vehiculo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class RegistrarSiniestroServiceTest {

    private static final String REQUEST_ID = "portal-asesores-0001";
    private static final ZoneId BOGOTA = ZoneId.of("America/Bogota");
    private static final LocalDate HOY = LocalDate.of(2026, 11, 20);
    private static final Clock RELOJ = Clock.fixed(ZonedDateTime.of(2026, 11, 20, 12, 0, 0, 0, BOGOTA).toInstant(), BOGOTA);
    private static final Vehiculo VEHICULO = new Vehiculo("KLM482", "AU-100231", 118_500_000L);
    private static final Poliza POLIZA = new Poliza("AU-100231", "CC", "43512880",
            LocalDate.of(2026, 2, 1), LocalDate.of(2027, 1, 31));

    @Mock
    private VehiculoRepositoryPort vehiculos;
    @Mock
    private PolizaRepositoryPort polizas;
    @Mock
    private SiniestroRepositoryPort siniestros;
    @Mock
    private SolicitudIdempotenteRepositoryPort solicitudes;
    @Mock
    private TransaccionPort transaccion;

    private RegistrarSiniestroService servicio;

    @BeforeEach
    void configurar() {
        when(transaccion.ejecutar(any())).thenAnswer(invocacion -> invocacion.getArgument(0));
        when(solicitudes.buscar(REQUEST_ID)).thenReturn(Mono.empty());
        servicio = new RegistrarSiniestroService(vehiculos, polizas, siniestros, solicitudes, transaccion, RELOJ);
    }

    @Test
    void debeRegistrarSiniestroAvisado_cuandoElVehiculoTieneCobertura() {
        when(vehiculos.buscarPorPlaca("KLM482")).thenReturn(Mono.just(VEHICULO));
        when(polizas.buscarPorNumero("AU-100231")).thenReturn(Mono.just(POLIZA));
        when(siniestros.siguienteConsecutivo()).thenReturn(Mono.just(9L));
        when(solicitudes.registrar(any())).thenReturn(Mono.empty());
        when(siniestros.registrar(any())).thenAnswer(invocacion -> Mono.just(invocacion.getArgument(0)));

        var resultado = servicio.registrar(REQUEST_ID, aviso("KLM482", HOY));

        StepVerifier.create(resultado)
                .expectNextMatches(siniestro -> siniestro.id().equals("S-26-0009")
                        && siniestro.estado() == EstadoSiniestro.avisado
                        && siniestro.fechaAviso().equals(HOY)
                        && siniestro.polizaNumero().equals("AU-100231"))
                .verifyComplete();
    }

    @Test
    void debeEmitirVehiculoNoAsegurado_cuandoLaPlacaNoExiste() {
        when(vehiculos.buscarPorPlaca("ZZZ999")).thenReturn(Mono.empty());

        var resultado = servicio.registrar(REQUEST_ID, aviso("ZZZ999", HOY));

        StepVerifier.create(resultado).expectError(VehiculoNoAseguradoException.class).verify();
    }

    @Test
    void debeEmitirPolizaNoEncontrada_cuandoLaPolizaDelVehiculoNoExiste() {
        when(vehiculos.buscarPorPlaca("KLM482")).thenReturn(Mono.just(VEHICULO));
        when(polizas.buscarPorNumero("AU-100231")).thenReturn(Mono.empty());

        var resultado = servicio.registrar(REQUEST_ID, aviso("KLM482", HOY));

        StepVerifier.create(resultado).expectError(PolizaNoEncontradaException.class).verify();
    }

    @Test
    void debeEmitirSinCobertura_cuandoLaOcurrenciaEstaFueraDeVigencia() {
        when(vehiculos.buscarPorPlaca("KLM482")).thenReturn(Mono.just(VEHICULO));
        when(polizas.buscarPorNumero("AU-100231")).thenReturn(Mono.just(POLIZA));

        var resultado = servicio.registrar(REQUEST_ID, aviso("KLM482", LocalDate.of(2026, 1, 31)));

        StepVerifier.create(resultado).expectError(SiniestroSinCoberturaException.class).verify();
        verify(siniestros, never()).siguienteConsecutivo();
    }

    @Test
    void debeEmitirFechaFutura_cuandoLaOcurrenciaEsPosteriorAHoy() {
        var resultado = servicio.registrar(REQUEST_ID, aviso("KLM482", HOY.plusDays(1)));

        StepVerifier.create(resultado).expectError(FechaOcurrenciaFuturaException.class).verify();
        verifyNoInteractions(vehiculos, polizas, siniestros);
    }

    private static AvisoSiniestro aviso(String placa, LocalDate fechaOcurrencia) {
        return new AvisoSiniestro(placa, fechaOcurrencia, Cobertura.PPD, 2_500_000L, "Golpe en puerta trasera");
    }

    @Test
    void debeGuardarLaClaveDeIdempotenciaConElIdDelSiniestro_cuandoElAvisoEsNuevo() {
        when(vehiculos.buscarPorPlaca("KLM482")).thenReturn(Mono.just(VEHICULO));
        when(polizas.buscarPorNumero("AU-100231")).thenReturn(Mono.just(POLIZA));
        when(siniestros.siguienteConsecutivo()).thenReturn(Mono.just(9L));
        when(solicitudes.registrar(any())).thenReturn(Mono.empty());
        when(siniestros.registrar(any())).thenAnswer(invocacion -> Mono.just(invocacion.getArgument(0)));

        var resultado = servicio.registrar(REQUEST_ID, aviso("KLM482", HOY));

        StepVerifier.create(resultado).expectNextCount(1).verifyComplete();
        verify(solicitudes).registrar(new SolicitudIdempotente(REQUEST_ID, OperacionIdempotente.AVISO, "S-26-0009"));
    }

    @Test
    void debeDevolverElSiniestroExistenteSinCrearOtro_cuandoEsUnReenvio() {
        when(solicitudes.buscar(REQUEST_ID))
                .thenReturn(Mono.just(new SolicitudIdempotente(REQUEST_ID, OperacionIdempotente.AVISO, "S-26-0009")));
        when(siniestros.buscarPorId("S-26-0009")).thenReturn(Mono.just(existente()));

        var resultado = servicio.registrar(REQUEST_ID, aviso("KLM482", HOY));

        StepVerifier.create(resultado)
                .expectNextMatches(siniestro -> siniestro.id().equals("S-26-0009"))
                .verifyComplete();
        verify(siniestros, never()).registrar(any());
        verifyNoInteractions(vehiculos, polizas);
    }

    @Test
    void debeEmitirClaveEnUso_cuandoLaXRequestIdSeUsoEnUnaLiquidacion() {
        when(solicitudes.buscar(REQUEST_ID))
                .thenReturn(Mono.just(new SolicitudIdempotente(REQUEST_ID, OperacionIdempotente.LIQUIDACION, "S-26-0004")));

        var resultado = servicio.registrar(REQUEST_ID, aviso("KLM482", HOY));

        StepVerifier.create(resultado).expectError(ClaveIdempotenciaEnUsoException.class).verify();
    }

    @Test
    void debeEmitirNoEncontrado_cuandoElReenvioApuntaAUnSiniestroInexistente() {
        when(solicitudes.buscar(REQUEST_ID))
                .thenReturn(Mono.just(new SolicitudIdempotente(REQUEST_ID, OperacionIdempotente.AVISO, "S-26-0009")));
        when(siniestros.buscarPorId("S-26-0009")).thenReturn(Mono.empty());

        var resultado = servicio.registrar(REQUEST_ID, aviso("KLM482", HOY));

        StepVerifier.create(resultado).expectError(SiniestroNoEncontradoException.class).verify();
    }

    @Test
    void debeResponderComoReenvio_cuandoOtraSolicitudConLaMismaClaveGanaLaCarrera() {
        when(solicitudes.buscar(REQUEST_ID)).thenReturn(Mono.empty(),
                Mono.just(new SolicitudIdempotente(REQUEST_ID, OperacionIdempotente.AVISO, "S-26-0009")));
        when(vehiculos.buscarPorPlaca("KLM482")).thenReturn(Mono.just(VEHICULO));
        when(polizas.buscarPorNumero("AU-100231")).thenReturn(Mono.just(POLIZA));
        when(siniestros.siguienteConsecutivo()).thenReturn(Mono.just(10L));
        when(solicitudes.registrar(any())).thenReturn(Mono.error(new SolicitudDuplicadaException()));
        when(siniestros.buscarPorId("S-26-0009")).thenReturn(Mono.just(existente()));

        var resultado = servicio.registrar(REQUEST_ID, aviso("KLM482", HOY));

        StepVerifier.create(resultado)
                .expectNextMatches(siniestro -> siniestro.id().equals("S-26-0009"))
                .verifyComplete();
        verify(siniestros, never()).registrar(any());
    }

    @Test
    void debePropagarSolicitudDuplicada_cuandoLaClaveEnCarreraYaNoExiste() {
        when(vehiculos.buscarPorPlaca("KLM482")).thenReturn(Mono.just(VEHICULO));
        when(polizas.buscarPorNumero("AU-100231")).thenReturn(Mono.just(POLIZA));
        when(siniestros.siguienteConsecutivo()).thenReturn(Mono.just(10L));
        when(solicitudes.registrar(any())).thenReturn(Mono.error(new SolicitudDuplicadaException()));

        var resultado = servicio.registrar(REQUEST_ID, aviso("KLM482", HOY));

        StepVerifier.create(resultado).expectError(SolicitudDuplicadaException.class).verify();
    }

    private static Siniestro existente() {
        return Siniestro.avisar("S-26-0009", aviso("KLM482", HOY), "AU-100231", HOY);
    }
}
