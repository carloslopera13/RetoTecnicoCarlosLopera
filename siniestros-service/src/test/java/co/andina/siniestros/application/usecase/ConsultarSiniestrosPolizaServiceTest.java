package co.andina.siniestros.application.usecase;

import co.andina.siniestros.application.port.in.FiltroSiniestrosPoliza;
import co.andina.siniestros.application.port.out.PolizaRepositoryPort;
import co.andina.siniestros.application.port.out.SiniestroRepositoryPort;
import co.andina.siniestros.domain.exception.PolizaNoEncontradaException;
import co.andina.siniestros.domain.exception.RangoConsultaInvalidoException;
import co.andina.siniestros.domain.model.Cobertura;
import co.andina.siniestros.domain.model.ConsultaSiniestros;
import co.andina.siniestros.domain.model.EstadoSiniestro;
import co.andina.siniestros.domain.model.SiniestroResumen;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ConsultarSiniestrosPolizaServiceTest {

    private static final ZoneId BOGOTA = ZoneId.of("America/Bogota");
    private static final Clock RELOJ = Clock.fixed(ZonedDateTime.of(2026, 11, 20, 12, 0, 0, 0, BOGOTA).toInstant(), BOGOTA);
    private static final LocalDate HOY = LocalDate.of(2026, 11, 20);

    @Mock
    private PolizaRepositoryPort polizas;
    @Mock
    private SiniestroRepositoryPort siniestros;

    private ConsultarSiniestrosPolizaService servicio;

    @BeforeEach
    void configurar() {
        servicio = new ConsultarSiniestrosPolizaService(polizas, siniestros, RELOJ);
    }

    @Test
    void debeConsultarConVentanaDeNoventaDias_cuandoNoLleganFiltros() {
        var esperada = new ConsultaSiniestros("FL-200455", LocalDate.of(2026, 8, 22), HOY, 0, 100);
        when(polizas.existe("FL-200455")).thenReturn(Mono.just(true));
        when(siniestros.buscarPorPoliza(esperada)).thenReturn(Flux.just(resumen("S-26-0005"), resumen("S-26-0004")));

        var resultado = servicio.consultar(new FiltroSiniestrosPoliza("FL-200455", null, null, null, null));

        StepVerifier.create(resultado)
                .assertNext(pagina -> {
                    assertThat(pagina.desde()).isEqualTo(LocalDate.of(2026, 8, 22));
                    assertThat(pagina.hasta()).isEqualTo(HOY);
                    assertThat(pagina.hayMas()).isFalse();
                    assertThat(pagina.siniestros()).extracting(SiniestroResumen::id).containsExactly("S-26-0005", "S-26-0004");
                })
                .verifyComplete();
    }

    @Test
    void debeIndicarQueHayMas_cuandoLaConsultaDevuelveUnaFilaDeExceso() {
        when(polizas.existe("FL-200455")).thenReturn(Mono.just(true));
        when(siniestros.buscarPorPoliza(any())).thenReturn(Flux.just(resumen("S-26-0005"), resumen("S-26-0004")));

        var resultado = servicio.consultar(new FiltroSiniestrosPoliza("FL-200455", null, null, 0, 1));

        StepVerifier.create(resultado)
                .assertNext(pagina -> {
                    assertThat(pagina.hayMas()).isTrue();
                    assertThat(pagina.siniestros()).hasSize(1);
                })
                .verifyComplete();
    }

    @Test
    void debeDevolverPaginaVacia_cuandoNoHaySiniestrosEnLaVentana() {
        when(polizas.existe("FL-200455")).thenReturn(Mono.just(true));
        when(siniestros.buscarPorPoliza(any())).thenReturn(Flux.empty());

        var resultado = servicio.consultar(new FiltroSiniestrosPoliza("FL-200455", null, null, null, null));

        StepVerifier.create(resultado)
                .assertNext(pagina -> assertThat(pagina.siniestros()).isEmpty())
                .verifyComplete();
    }

    @Test
    void debeEmitirPolizaNoEncontrada_cuandoLaPolizaNoExiste() {
        when(polizas.existe("XX-000000")).thenReturn(Mono.just(false));

        var resultado = servicio.consultar(new FiltroSiniestrosPoliza("XX-000000", null, null, null, null));

        StepVerifier.create(resultado).expectError(PolizaNoEncontradaException.class).verify();
        verify(siniestros, never()).buscarPorPoliza(any());
    }

    @Test
    void debeEmitirRangoInvalido_cuandoDesdeEsPosteriorAHasta() {
        var filtro = new FiltroSiniestrosPoliza("FL-200455", HOY, HOY.minusDays(1), null, null);

        var resultado = servicio.consultar(filtro);

        StepVerifier.create(resultado).expectError(RangoConsultaInvalidoException.class).verify();
        verifyNoInteractions(polizas, siniestros);
    }

    private static SiniestroResumen resumen(String id) {
        return new SiniestroResumen(id, "TSZ655", HOY, Cobertura.PPD, null, null, EstadoSiniestro.avisado);
    }
}
