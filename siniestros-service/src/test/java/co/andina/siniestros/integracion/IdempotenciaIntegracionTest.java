package co.andina.siniestros.integracion;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.time.Clock;
import java.time.Duration;
import java.time.ZoneId;
import java.time.ZonedDateTime;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("local")
class IdempotenciaIntegracionTest {

    private static final ZoneId BOGOTA = ZoneId.of("America/Bogota");
    private static final String AVISO = """
            {"placa":"KLM482","fecha_ocurrencia":"2026-11-20","cobertura_reportada":"PPD",
             "valor_estimado_reparacion":2500000,"descripcion":"%s"}""";
    private static final String LIQUIDACION = """
            {"beneficiario":{"tipo_documento":"NIT","numero_documento":"900123456","nombre":"Taller"},
             "cuenta":{"banco":"Bancolombia","tipo":"AHORROS","numero":"05504821773019"}}""";

    @TestConfiguration
    static class RelojFijoConfig {

        @Bean
        @Primary
        Clock relojFijo() {
            return Clock.fixed(ZonedDateTime.of(2026, 11, 20, 12, 0, 0, 0, BOGOTA).toInstant(), BOGOTA);
        }
    }

    @LocalServerPort
    private int puerto;

    @Autowired
    private DatabaseClient clienteBd;

    private WebTestClient cliente;

    @BeforeEach
    void configurar() {
        cliente = WebTestClient.bindToServer().baseUrl(base()).responseTimeout(Duration.ofSeconds(30)).build();
    }

    @Test
    void debeDevolverElMismoIdYCrearUnaSolaFila_cuandoSeReenviaElAvisoConLaMismaXRequestId() {
        var primero = avisar("aviso-reenvio-1", "Reenvio idempotente del aviso").expectStatus().isCreated()
                .expectBody(String.class).returnResult().getResponseBody();

        var segundo = avisar("aviso-reenvio-1", "Reenvio idempotente del aviso");

        segundo.expectStatus().isCreated().expectBody(String.class).isEqualTo(primero);
        StepVerifier.create(contarPorDescripcion("Reenvio idempotente del aviso")).expectNext(1L).verifyComplete();
    }

    @Test
    void debeResponderIgualYCrearUnaSolaOrden_cuandoSeReenviaLaLiquidacionEnSecuencia() {
        var primero = liquidar("S-26-0004", "liq-secuencial-1").expectStatus().isOk()
                .expectBody(String.class).returnResult().getResponseBody();

        var segundo = liquidar("S-26-0004", "liq-secuencial-1");

        segundo.expectStatus().isOk().expectBody(String.class).isEqualTo(primero);
        StepVerifier.create(ordenesDe("S-26-0004")).expectNext(1L).verifyComplete();
    }

    @Test
    void debeResponderIgualYCrearUnaSolaOrden_cuandoLlegaElReenvioConcurrente() {
        var webClient = WebClient.create(base());

        var ambas = Mono.zip(liquidarReactivo(webClient, "S-26-0006", "liq-concurrente-1"),
                liquidarReactivo(webClient, "S-26-0006", "liq-concurrente-1"));

        StepVerifier.create(ambas)
                .assertNext(respuestas -> {
                    assertThat(respuestas.getT1().getStatusCode().value()).isEqualTo(200);
                    assertThat(respuestas.getT2().getStatusCode().value()).isEqualTo(200);
                    assertThat(respuestas.getT1().getBody()).isEqualTo(respuestas.getT2().getBody());
                })
                .verifyComplete();
        StepVerifier.create(ordenesDe("S-26-0006")).expectNext(1L).verifyComplete();
    }

    @Test
    void debeResponder409_cuandoLaMismaXRequestIdSeUsaConOtroSiniestro() {
        liquidar("S-26-0002", "liq-otro-siniestro-1").expectStatus().isOk();

        var respuesta = liquidar("S-26-0005", "liq-otro-siniestro-1");

        respuesta.expectStatus().isEqualTo(409);
        StepVerifier.create(ordenesDe("S-26-0005")).expectNext(0L).verifyComplete();
    }

    @Test
    void debeResponder409_cuandoLaXRequestIdDeUnAvisoSeUsaEnUnaLiquidacion() {
        avisar("aviso-y-liquidacion-1", "Golpe en puerta trasera").expectStatus().isCreated();

        var respuesta = liquidar("S-26-0008", "aviso-y-liquidacion-1");

        respuesta.expectStatus().isEqualTo(409);
    }

    @Test
    void debeResponder400_cuandoFaltaLaCabecera() {
        var respuesta = cliente.post().uri("/siniestros/S-26-0008/liquidacion").contentType(MediaType.APPLICATION_JSON)
                .bodyValue(LIQUIDACION).exchange();

        respuesta.expectStatus().isBadRequest();
    }

    @Test
    void debeResponder400_cuandoLaCabeceraTieneSesentaYCincoCaracteres() {
        var respuesta = liquidar("S-26-0008", "a".repeat(65));

        respuesta.expectStatus().isBadRequest();
    }

    private WebTestClient.ResponseSpec avisar(String requestId, String descripcion) {
        return cliente.post().uri("/siniestros").header("X-Request-Id", requestId)
                .contentType(MediaType.APPLICATION_JSON).bodyValue(AVISO.formatted(descripcion)).exchange();
    }

    private WebTestClient.ResponseSpec liquidar(String id, String requestId) {
        return cliente.post().uri("/siniestros/{id}/liquidacion", id).header("X-Request-Id", requestId)
                .contentType(MediaType.APPLICATION_JSON).bodyValue(LIQUIDACION).exchange();
    }

    private static Mono<org.springframework.http.ResponseEntity<String>> liquidarReactivo(WebClient webClient, String id,
                                                                                         String requestId) {
        return webClient.post().uri("/siniestros/{id}/liquidacion", id).header("X-Request-Id", requestId)
                .contentType(MediaType.APPLICATION_JSON).bodyValue(LIQUIDACION)
                .retrieve().toEntity(String.class);
    }

    private Mono<Long> ordenesDe(String id) {
        return clienteBd.sql("SELECT COUNT(*) AS total FROM orden_pago WHERE siniestro_id = :id").bind("id", id)
                .map(fila -> fila.get("total", Long.class)).one();
    }

    private Mono<Long> contarPorDescripcion(String descripcion) {
        return clienteBd.sql("SELECT COUNT(*) AS total FROM siniestro WHERE descripcion = :descripcion")
                .bind("descripcion", descripcion).map(fila -> fila.get("total", Long.class)).one();
    }

    private String base() {
        return "http://localhost:" + puerto;
    }
}
