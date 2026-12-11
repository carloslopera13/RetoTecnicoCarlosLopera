package co.andina.siniestros.integracion;

import co.andina.siniestros.application.port.in.EnviarOrdenesPagoUseCase;
import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.client.ResponseDefinitionBuilder;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.MediaType;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.time.Duration;
import java.util.Map;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.matchingJsonPath;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.options;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("local")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@ExtendWith(OutputCaptureExtension.class)
class PagoTesoreriaIntegracionTest {

    private static final String TOKEN = "tok-integracion-7f3a";
    private static final String DOCUMENTO_TALLER = "900123456";
    private static final String CUENTA_TALLER = "05504821773019";
    private static final String RUTA_ORDENES = "/v2/ordenes-pago";
    private static final long LIMITE_LIQUIDACION_MS = 3_000;
    private static final Duration ESPERA_MAYOR_QUE_BACKOFF_INICIAL = Duration.ofSeconds(1);

    private static final WireMockServer TESORERIA = iniciarTesoreria();

    @DynamicPropertySource
    static void propiedadesTesoreria(DynamicPropertyRegistry registro) {
        registro.add("tesoreria.url-base", TESORERIA::baseUrl);
        registro.add("tesoreria.despachador.habilitado", () -> "true");
        registro.add("tesoreria.despachador.intervalo", () -> "200ms");
        registro.add("tesoreria.despachador.espaciado", () -> "10ms");
        registro.add("tesoreria.despachador.backoff-inicial", () -> "300ms");
        registro.add("tesoreria.despachador.backoff-maximo", () -> "1s");
    }

    @LocalServerPort
    private int puerto;

    @Autowired
    private DatabaseClient clienteBd;

    @Autowired
    private EnviarOrdenesPagoUseCase enviarOrdenesPago;

    private WebTestClient cliente;

    private static WireMockServer iniciarTesoreria() {
        var servidor = new WireMockServer(options().dynamicPort());
        servidor.start();
        servidor.stubFor(post("/oauth/token").willReturn(json(200,
                "{\"access_token\":\"" + TOKEN + "\",\"token_type\":\"Bearer\",\"expires_in\":900}")));
        servidor.stubFor(post(RUTA_ORDENES)
                .withRequestBody(matchingJsonPath("$.referencia_externa", equalTo("S-26-0004")))
                .willReturn(json(504, "{\"error\":\"gateway_timeout\"}")));
        servidor.stubFor(get(urlPathEqualTo(RUTA_ORDENES))
                .withQueryParam("referencia_externa", equalTo("S-26-0004"))
                .willReturn(json(200, "[{\"orden_id\":\"OP-9\",\"referencia_externa\":\"S-26-0004\",\"valor\":54900000,\"estado\":\"REGISTRADA\"}]")));
        servidor.stubFor(post(RUTA_ORDENES)
                .withRequestBody(matchingJsonPath("$.referencia_externa", equalTo("S-26-0006")))
                .willReturn(json(201, "{\"orden_id\":\"OP-10\",\"estado\":\"REGISTRADA\"}").withFixedDelay(9_000)));
        servidor.stubFor(get(urlPathEqualTo(RUTA_ORDENES))
                .withQueryParam("referencia_externa", equalTo("S-26-0006"))
                .willReturn(json(200, "[]")));
        return servidor;
    }

    @AfterAll
    static void detenerTesoreria() {
        TESORERIA.stop();
    }

    @BeforeEach
    void configurar() {
        cliente = WebTestClient.bindToServer().baseUrl("http://localhost:" + puerto)
                .responseTimeout(Duration.ofSeconds(30)).build();
    }

    @Test
    @Order(1)
    void debeQuedarRegistradaConUnSoloPost_cuandoLaTesoreriaResponde504YLaOrdenSiSeCreo(CapturedOutput salida) {
        liquidar("S-26-0004", "liq-504-1").expectStatus().isOk().expectBody().jsonPath("$.estado_pago").isEqualTo("PENDIENTE");

        var orden = esperarEstado("S-26-0004", "REGISTRADA");

        StepVerifier.create(orden)
                .assertNext(fila -> assertThat(fila.get("ORDEN_ID_TESORERIA")).isEqualTo("OP-9"))
                .verifyComplete();
        TESORERIA.verify(1, postRequestedFor(urlEqualTo(RUTA_ORDENES))
                .withRequestBody(matchingJsonPath("$.referencia_externa", equalTo("S-26-0004"))));
        liquidar("S-26-0004", "liq-504-1").expectStatus().isOk().expectBody()
                .jsonPath("$.estado_pago").isEqualTo("REGISTRADA")
                .jsonPath("$.orden_id").isEqualTo("OP-9");
        assertThat(salida.getAll()).doesNotContain(DOCUMENTO_TALLER, CUENTA_TALLER, TOKEN, "secreto-solo-desarrollo");
    }

    @Test
    @Order(2)
    void debeResponderPendienteEnMenosDeTresSegundos_cuandoLaTesoreriaTardaNueveSegundos() {
        long inicio = System.nanoTime();

        var respuesta = liquidar("S-26-0006", "liq-lenta-1");

        respuesta.expectStatus().isOk().expectBody().jsonPath("$.estado_pago").isEqualTo("PENDIENTE");
        assertThat(Duration.ofNanos(System.nanoTime() - inicio).toMillis()).isLessThan(LIMITE_LIQUIDACION_MS);
    }

    @Test
    @Order(3)
    void debeEnviarUnSoloPost_cuandoOtroDespachoCorreMientrasElEnvioLentoSigueEnCurso() {
        StepVerifier.create(esperarPostsRecibidos("S-26-0006")).expectNextCount(1).verifyComplete();

        var despachosConcurrentes = Mono.delay(ESPERA_MAYOR_QUE_BACKOFF_INICIAL)
                .thenMany(Flux.merge(enviarOrdenesPago.despacharPendientes(), enviarOrdenesPago.despacharPendientes()));

        StepVerifier.create(despachosConcurrentes).verifyComplete();
        StepVerifier.create(esperarEstado("S-26-0006", "REGISTRADA"))
                .assertNext(fila -> assertThat(fila.get("ORDEN_ID_TESORERIA")).isEqualTo("OP-10"))
                .verifyComplete();
        TESORERIA.verify(1, postRequestedFor(urlEqualTo(RUTA_ORDENES))
                .withRequestBody(matchingJsonPath("$.referencia_externa", equalTo("S-26-0006"))));
    }

    private Mono<Integer> esperarPostsRecibidos(String referencia) {
        return Mono.fromSupplier(() -> TESORERIA.findAll(postRequestedFor(urlEqualTo(RUTA_ORDENES))
                        .withRequestBody(matchingJsonPath("$.referencia_externa", equalTo(referencia)))).size())
                .filter(recibidos -> recibidos > 0)
                .repeatWhenEmpty(150, intentos -> intentos.delayElements(Duration.ofMillis(200)));
    }

    private WebTestClient.ResponseSpec liquidar(String id, String requestId) {
        var cuerpo = """
                {"beneficiario":{"tipo_documento":"NIT","numero_documento":"%s","nombre":"Taller"},
                 "cuenta":{"banco":"Bancolombia","tipo":"AHORROS","numero":"%s"}}""".formatted(DOCUMENTO_TALLER, CUENTA_TALLER);
        return cliente.post().uri("/siniestros/{id}/liquidacion", id).header("X-Request-Id", requestId)
                .contentType(MediaType.APPLICATION_JSON).bodyValue(cuerpo).exchange();
    }

    private Mono<Map<String, Object>> esperarEstado(String siniestroId, String estado) {
        return Mono.defer(() -> clienteBd.sql("SELECT * FROM orden_pago WHERE siniestro_id = :id").bind("id", siniestroId)
                        .fetch().one())
                .filter(fila -> estado.equals(fila.get("ESTADO")))
                .repeatWhenEmpty(150, intentos -> intentos.delayElements(Duration.ofMillis(200)));
    }

    private static ResponseDefinitionBuilder json(int codigo, String cuerpo) {
        return aResponse().withStatus(codigo).withHeader("Content-Type", "application/json").withBody(cuerpo);
    }
}
