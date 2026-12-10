package co.andina.siniestros.infrastructure.adapter.in.rest;

import co.andina.siniestros.application.port.in.ConsultarSiniestrosPolizaUseCase;
import co.andina.siniestros.application.port.in.FiltroSiniestrosPoliza;
import co.andina.siniestros.domain.exception.PolizaNoEncontradaException;
import co.andina.siniestros.domain.exception.RangoConsultaInvalidoException;
import co.andina.siniestros.domain.model.Cobertura;
import co.andina.siniestros.domain.model.EstadoSiniestro;
import co.andina.siniestros.domain.model.PaginaSiniestros;
import co.andina.siniestros.domain.model.SiniestroResumen;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webflux.test.autoconfigure.WebFluxTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;

import java.time.LocalDate;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@WebFluxTest(PolizaSiniestrosController.class)
class PolizaSiniestrosControllerTest {

    @Autowired
    private WebTestClient cliente;

    @MockitoBean
    private ConsultarSiniestrosPolizaUseCase consultarSiniestros;

    @Test
    void debeResponder200ConLaPagina_cuandoLaPolizaExiste() {
        var pagina = new PaginaSiniestros("FL-200455", LocalDate.of(2026, 8, 22), LocalDate.of(2026, 11, 20), 0, 100, false,
                List.of(new SiniestroResumen("S-26-0005", "TSZ655", LocalDate.of(2026, 10, 30), Cobertura.PPD, Cobertura.PTD,
                        168_030_000L, EstadoSiniestro.liquidado)));
        when(consultarSiniestros.consultar(any())).thenReturn(Mono.just(pagina));

        var respuesta = cliente.get().uri("/polizas/FL-200455/siniestros").exchange();

        respuesta.expectStatus().isOk().expectBody().json("""
                {"poliza":"FL-200455","desde":"2026-08-22","hasta":"2026-11-20","pagina":0,"tamano":100,"hay_mas":false,
                 "siniestros":[{"id":"S-26-0005","placa":"TSZ655","fecha_ocurrencia":"2026-10-30","cobertura":"PTD",
                                "valor_a_pagar":168030000,"estado":"liquidado"}]}""", true);
    }

    @Test
    void debeEnviarLosFiltrosAlCasoDeUso_cuandoLleganEnLaConsulta() {
        when(consultarSiniestros.consultar(any())).thenReturn(Mono.error(new PolizaNoEncontradaException("FL-200455")));

        cliente.get().uri("/polizas/FL-200455/siniestros?desde=2026-01-01&hasta=2026-12-31&pagina=2&tamano=50").exchange();

        verify(consultarSiniestros).consultar(new FiltroSiniestrosPoliza("FL-200455", LocalDate.of(2026, 1, 1),
                LocalDate.of(2026, 12, 31), 2, 50));
    }

    @Test
    void debeResponder404_cuandoLaPolizaNoExiste() {
        when(consultarSiniestros.consultar(any())).thenReturn(Mono.error(new PolizaNoEncontradaException("XX-000000")));

        var respuesta = cliente.get().uri("/polizas/XX-000000/siniestros").exchange();

        respuesta.expectStatus().isNotFound().expectBody().jsonPath("$.status").isEqualTo(404);
    }

    @Test
    void debeResponder400_cuandoElRangoEsInvalido() {
        when(consultarSiniestros.consultar(any())).thenReturn(Mono.error(new RangoConsultaInvalidoException("rango")));

        var respuesta = cliente.get().uri("/polizas/FL-200455/siniestros?desde=2026-12-01&hasta=2026-01-01").exchange();

        respuesta.expectStatus().isBadRequest().expectBody().jsonPath("$.detail").isEqualTo("rango");
    }

    @Test
    void debeResponder400_cuandoLaFechaEstaMalFormada() {
        var respuesta = cliente.get().uri("/polizas/FL-200455/siniestros?desde=2026-13-01").exchange();

        respuesta.expectStatus().isBadRequest();
        verifyNoInteractions(consultarSiniestros);
    }

    @Test
    void debeResponder400_cuandoLaPaginaNoEsNumerica() {
        var respuesta = cliente.get().uri("/polizas/FL-200455/siniestros?pagina=uno").exchange();

        respuesta.expectStatus().isBadRequest();
        verifyNoInteractions(consultarSiniestros);
    }

    @Test
    void debeResponder400_cuandoElNumeroDePolizaTieneCaracteresInvalidos() {
        var respuesta = cliente.get().uri("/polizas/fl_200455/siniestros").exchange();

        respuesta.expectStatus().isBadRequest().expectBody().jsonPath("$.errores[0].campo").isEqualTo("numero");
        verifyNoInteractions(consultarSiniestros);
    }

    @Test
    void debeResponder404_cuandoLaRutaNoExiste() {
        var respuesta = cliente.get().uri("/rutas/inexistentes").exchange();

        respuesta.expectStatus().isNotFound();
    }
}
