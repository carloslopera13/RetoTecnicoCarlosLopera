package co.andina.siniestros.infrastructure.adapter.out.tesoreria;

import co.andina.siniestros.application.port.out.OrdenTesoreria;
import co.andina.siniestros.application.port.out.ResultadoEnvio;
import co.andina.siniestros.application.port.out.SolicitudOrdenPago;
import co.andina.siniestros.domain.model.Beneficiario;
import co.andina.siniestros.domain.model.CuentaBancaria;
import co.andina.siniestros.infrastructure.config.TesoreriaConfig;
import co.andina.siniestros.infrastructure.config.TesoreriaProperties;
import co.andina.siniestros.soporte.RelojAjustable;
import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.client.MappingBuilder;
import com.github.tomakehurst.wiremock.client.ResponseDefinitionBuilder;
import com.github.tomakehurst.wiremock.stubbing.Scenario;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import reactor.test.StepVerifier;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Base64;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.containing;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.equalToJson;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.options;
import static org.assertj.core.api.Assertions.assertThat;

class TesoreriaClientContratoTest {

    private static final String CLIENT_ID = "siniestros-service";
    private static final String CLIENT_SECRET = "secreto-de-prueba";
    private static final String TOKEN = "tok-contrato-1";
    private static final String RUTA_TOKEN = "/oauth/token";
    private static final String RUTA_ORDENES = "/v2/ordenes-pago";
    private static final Duration TIMEOUT_GENERAL = Duration.ofSeconds(10);
    private static final Duration TIMEOUT_CORTO = Duration.ofMillis(500);
    private static final SolicitudOrdenPago SOLICITUD = new SolicitudOrdenPago("S-26-0004", 54_900_000L,
            new Beneficiario("NIT", "900123456", "Taller Diesel Andino S.A.S."),
            new CuentaBancaria("Bancolombia", "AHORROS", "05504821773019"));
    private static final String CUERPO_ESPERADO = """
            {"referencia_externa":"S-26-0004",
             "beneficiario":{"tipo_documento":"NIT","numero_documento":"900123456","nombre":"Taller Diesel Andino S.A.S."},
             "cuenta":{"banco":"Bancolombia","tipo":"AHORROS","numero":"05504821773019"},
             "valor":54900000,
             "concepto":"Indemnizacion siniestro S-26-0004"}""";

    private static WireMockServer tesoreria;

    private RelojAjustable reloj;
    private TesoreriaClient cliente;

    @BeforeAll
    static void iniciarTesoreria() {
        tesoreria = new WireMockServer(options().dynamicPort());
        tesoreria.start();
    }

    @AfterAll
    static void detenerTesoreria() {
        tesoreria.stop();
    }

    @BeforeEach
    void configurar() {
        tesoreria.resetAll();
        tesoreria.stubFor(post(RUTA_TOKEN).willReturn(json(200,
                "{\"access_token\":\"" + TOKEN + "\",\"token_type\":\"Bearer\",\"expires_in\":900}")));
        reloj = new RelojAjustable(Instant.parse("2026-11-30T15:00:00Z"), ZoneId.of("America/Bogota"));
        cliente = crearCliente(tesoreria.baseUrl(), TIMEOUT_GENERAL);
    }

    @Test
    void debePedirElTokenConClientCredentialsYBasic_cuandoEnviaLaPrimeraOrden() {
        dadoPost(json(201, "{\"orden_id\":\"OP-1\",\"estado\":\"REGISTRADA\"}"));

        var resultado = cliente.registrarOrden(SOLICITUD);

        StepVerifier.create(resultado).expectNext(new ResultadoEnvio.Registrada("OP-1")).verifyComplete();
        tesoreria.verify(1, postRequestedFor(urlEqualTo(RUTA_TOKEN))
                .withHeader("Authorization", equalTo("Basic " + base64(CLIENT_ID + ":" + CLIENT_SECRET)))
                .withHeader("Content-Type", containing("application/x-www-form-urlencoded"))
                .withRequestBody(equalTo("grant_type=client_credentials")));
    }

    @Test
    void debeEnviarLaOrdenConBearerYElCuerpoDelContrato_cuandoRegistraUnaOrden() {
        dadoPost(json(201, "{\"orden_id\":\"OP-1\",\"estado\":\"REGISTRADA\"}"));

        var resultado = cliente.registrarOrden(SOLICITUD);

        StepVerifier.create(resultado).expectNext(new ResultadoEnvio.Registrada("OP-1")).verifyComplete();
        tesoreria.verify(1, postRequestedFor(urlEqualTo(RUTA_ORDENES))
                .withHeader("Authorization", equalTo("Bearer " + TOKEN))
                .withHeader("Content-Type", containing("application/json"))
                .withRequestBody(equalToJson(CUERPO_ESPERADO)));
    }

    @Test
    void debeTraducirARechazada_cuandoLaTesoreriaResponde400() {
        dadoPost(json(400, "{\"error\":\"invalid_request\"}"));

        var resultado = cliente.registrarOrden(SOLICITUD);

        StepVerifier.create(resultado).expectNextMatches(ResultadoEnvio.Rechazada.class::isInstance).verifyComplete();
    }

    @Test
    void debeTraducirANoAutorizadaYPedirTokenNuevo_cuandoLaTesoreriaResponde401() {
        dadoPost(json(401, "{\"error\":\"invalid_token\"}"));

        var resultado = cliente.registrarOrden(SOLICITUD).then(cliente.registrarOrden(SOLICITUD));

        StepVerifier.create(resultado).expectNext(new ResultadoEnvio.NoAutorizada()).verifyComplete();
        tesoreria.verify(2, postRequestedFor(urlEqualTo(RUTA_TOKEN)));
    }

    @Test
    void debeTraducirALimitadaConRetryAfter_cuandoLaTesoreriaResponde429() {
        dadoPost(json(429, "{}").withHeader("Retry-After", "7"));

        var resultado = cliente.registrarOrden(SOLICITUD);

        StepVerifier.create(resultado).expectNext(new ResultadoEnvio.Limitada(Duration.ofSeconds(7))).verifyComplete();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "Wed, 21 Oct 2026 07:28:00 GMT"})
    void debeUsarUnSegundo_cuandoElRetryAfterFaltaONoEsNumerico(String retryAfter) {
        var respuesta = json(429, "{}");
        dadoPost(retryAfter.isEmpty() ? respuesta : respuesta.withHeader("Retry-After", retryAfter));

        var resultado = cliente.registrarOrden(SOLICITUD);

        StepVerifier.create(resultado).expectNext(new ResultadoEnvio.Limitada(Duration.ofSeconds(1))).verifyComplete();
    }

    @ParameterizedTest
    @ValueSource(ints = {503, 504, 500})
    void debeTraducirAIncierta_cuandoLaTesoreriaRespondeUnErrorTransitorio(int codigo) {
        dadoPost(json(codigo, "{}"));

        var resultado = cliente.registrarOrden(SOLICITUD);

        StepVerifier.create(resultado).expectNextMatches(ResultadoEnvio.Incierta.class::isInstance).verifyComplete();
    }

    @Test
    void debeTraducirAIncierta_cuandoLaRespuestaTardaMasQueElTimeout() {
        dadoPost(json(201, "{\"orden_id\":\"OP-1\",\"estado\":\"REGISTRADA\"}").withFixedDelay(2000));
        var clienteConTimeoutCorto = crearCliente(tesoreria.baseUrl(), TIMEOUT_CORTO);

        var resultado = clienteConTimeoutCorto.registrarOrden(SOLICITUD);

        StepVerifier.create(resultado).expectNextMatches(ResultadoEnvio.Incierta.class::isInstance).verifyComplete();
    }

    @Test
    void debeTraducirAIncierta_cuandoLa201LlegaSinCuerpo() {
        dadoPost(aResponse().withStatus(201));

        var resultado = cliente.registrarOrden(SOLICITUD);

        StepVerifier.create(resultado).expectNextMatches(ResultadoEnvio.Incierta.class::isInstance).verifyComplete();
    }

    @Test
    void debeTraducirAInciertaSinEnviarLaOrden_cuandoNoSeObtieneElToken() {
        tesoreria.stubFor(post(RUTA_TOKEN).willReturn(json(401, "{\"error\":\"invalid_client\"}")));

        var resultado = cliente.registrarOrden(SOLICITUD);

        StepVerifier.create(resultado).expectNextMatches(ResultadoEnvio.Incierta.class::isInstance).verifyComplete();
        tesoreria.verify(0, postRequestedFor(urlEqualTo(RUTA_ORDENES)));
    }

    @Test
    void debeTraducirAIncierta_cuandoLaTesoreriaNoEstaDisponible() {
        var sinServidor = crearCliente("http://localhost:1", TIMEOUT_GENERAL);

        var resultado = sinServidor.registrarOrden(SOLICITUD);

        StepVerifier.create(resultado).expectNextMatches(ResultadoEnvio.Incierta.class::isInstance).verifyComplete();
    }

    @Test
    void debeReutilizarElToken_cuandoSeEnvianDosOrdenesSeguidas() {
        dadoPost(json(201, "{\"orden_id\":\"OP-1\",\"estado\":\"REGISTRADA\"}"));

        var resultado = cliente.registrarOrden(SOLICITUD).then(cliente.registrarOrden(SOLICITUD));

        StepVerifier.create(resultado).expectNextCount(1).verifyComplete();
        tesoreria.verify(1, postRequestedFor(urlEqualTo(RUTA_TOKEN)));
        tesoreria.verify(2, postRequestedFor(urlEqualTo(RUTA_ORDENES)));
    }

    @Test
    void debeConservarElToken_cuandoFaltanMasDeSesentaSegundosParaExpirar() {
        dadoPost(json(201, "{\"orden_id\":\"OP-1\",\"estado\":\"REGISTRADA\"}"));
        StepVerifier.create(cliente.registrarOrden(SOLICITUD)).expectNextCount(1).verifyComplete();
        reloj.avanzar(Duration.ofSeconds(900 - 61));

        var resultado = cliente.registrarOrden(SOLICITUD);

        StepVerifier.create(resultado).expectNextCount(1).verifyComplete();
        tesoreria.verify(1, postRequestedFor(urlEqualTo(RUTA_TOKEN)));
    }

    @Test
    void debePedirTokenNuevo_cuandoFaltanCincuentaYNueveSegundosParaExpirar() {
        dadoPost(json(201, "{\"orden_id\":\"OP-1\",\"estado\":\"REGISTRADA\"}"));
        StepVerifier.create(cliente.registrarOrden(SOLICITUD)).expectNextCount(1).verifyComplete();
        reloj.avanzar(Duration.ofSeconds(900 - 59));

        var resultado = cliente.registrarOrden(SOLICITUD);

        StepVerifier.create(resultado).expectNextCount(1).verifyComplete();
        tesoreria.verify(2, postRequestedFor(urlEqualTo(RUTA_TOKEN)));
    }

    @Test
    void debeReintentarElToken_cuandoLaSolicitudAnteriorDeTokenFallo() {
        tesoreria.stubFor(post(RUTA_TOKEN).inScenario("token").whenScenarioStateIs(Scenario.STARTED)
                .willReturn(json(503, "{}")).willSetStateTo("disponible"));
        tesoreria.stubFor(post(RUTA_TOKEN).inScenario("token").whenScenarioStateIs("disponible")
                .willReturn(json(200, "{\"access_token\":\"" + TOKEN + "\",\"token_type\":\"Bearer\",\"expires_in\":900}")));
        dadoPost(json(201, "{\"orden_id\":\"OP-1\",\"estado\":\"REGISTRADA\"}"));

        var resultado = cliente.registrarOrden(SOLICITUD).then(cliente.registrarOrden(SOLICITUD));

        StepVerifier.create(resultado).expectNext(new ResultadoEnvio.Registrada("OP-1")).verifyComplete();
        tesoreria.verify(1, postRequestedFor(urlEqualTo(RUTA_ORDENES)));
    }

    @Test
    void debeConsultarPorReferenciaConBearer_cuandoNoHayOrdenes() {
        dadaConsulta(json(200, "[]"));

        var resultado = cliente.buscarPorReferencia("S-26-0004");

        StepVerifier.create(resultado).assertNext(ordenes -> assertThat(ordenes).isEmpty()).verifyComplete();
        tesoreria.verify(1, getRequestedFor(urlPathEqualTo(RUTA_ORDENES))
                .withQueryParam("referencia_externa", equalTo("S-26-0004"))
                .withHeader("Authorization", equalTo("Bearer " + TOKEN)));
    }

    @Test
    void debeParsearLaOrden_cuandoLaConsultaDevuelveUna() {
        dadaConsulta(json(200, "[{\"orden_id\":\"OP-1\",\"referencia_externa\":\"S-26-0004\",\"valor\":54900000,\"estado\":\"REGISTRADA\"}]"));

        var resultado = cliente.buscarPorReferencia("S-26-0004");

        StepVerifier.create(resultado)
                .assertNext(ordenes -> assertThat(ordenes)
                        .containsExactly(new OrdenTesoreria("OP-1", "S-26-0004", 54_900_000L, "REGISTRADA")))
                .verifyComplete();
    }

    @Test
    void debeParsearAmbas_cuandoLaConsultaDevuelveDosOrdenes() {
        dadaConsulta(json(200, """
                [{"orden_id":"OP-1","referencia_externa":"S-26-0004","valor":54900000,"estado":"REGISTRADA"},
                 {"orden_id":"OP-2","referencia_externa":"S-26-0004","valor":54900000,"estado":"REGISTRADA"}]"""));

        var resultado = cliente.buscarPorReferencia("S-26-0004");

        StepVerifier.create(resultado)
                .assertNext(ordenes -> assertThat(ordenes).extracting(OrdenTesoreria::ordenId).containsExactly("OP-1", "OP-2"))
                .verifyComplete();
    }

    @Test
    void debeEmitirErrorEInvalidarElToken_cuandoLaConsultaResponde401() {
        dadaConsulta(json(401, "{\"error\":\"invalid_token\"}"));

        var resultado = cliente.buscarPorReferencia("S-26-0004").onErrorResume(error -> cliente.buscarPorReferencia("S-26-0004"));

        StepVerifier.create(resultado).expectError(ConsultaTesoreriaException.class).verify();
        tesoreria.verify(2, postRequestedFor(urlEqualTo(RUTA_TOKEN)));
    }

    @Test
    void debeEmitirError_cuandoLaConsultaRespondeUnError() {
        dadaConsulta(json(503, "{}"));

        var resultado = cliente.buscarPorReferencia("S-26-0004");

        StepVerifier.create(resultado).expectError(ConsultaTesoreriaException.class).verify();
        tesoreria.verify(1, postRequestedFor(urlEqualTo(RUTA_TOKEN)));
    }

    @Test
    void debeOcultarTokenYDatosSensibles_cuandoSeConviertenATexto() {
        var token = new TokenTesoreria(TOKEN, Instant.parse("2026-11-30T15:14:00Z"));
        var propiedades = propiedades("http://localhost", TIMEOUT_GENERAL);

        var texto = token + " " + propiedades + " " + SOLICITUD
                + " " + co.andina.siniestros.infrastructure.adapter.out.tesoreria.dto.OrdenPagoTesoreriaRequest.de(SOLICITUD, "c")
                + " " + new co.andina.siniestros.infrastructure.adapter.out.tesoreria.dto.TokenTesoreriaResponse(TOKEN, "Bearer", 900);

        assertThat(texto).doesNotContain(TOKEN, CLIENT_SECRET, "900123456", "05504821773019");
    }

    private TesoreriaClient crearCliente(String urlBase, Duration timeoutRespuesta) {
        var propiedades = propiedades(urlBase, timeoutRespuesta);
        var webClient = TesoreriaConfig.crearWebClient(propiedades);
        return new TesoreriaClient(webClient, new ProveedorTokenTesoreria(webClient, propiedades, reloj), propiedades);
    }

    private static TesoreriaProperties propiedades(String urlBase, Duration timeoutRespuesta) {
        return new TesoreriaProperties(urlBase, CLIENT_ID, CLIENT_SECRET, Duration.ofSeconds(2), timeoutRespuesta, null);
    }

    private static void dadoPost(ResponseDefinitionBuilder respuesta) {
        tesoreria.stubFor(post(RUTA_ORDENES).willReturn(respuesta));
    }

    private static void dadaConsulta(ResponseDefinitionBuilder respuesta) {
        MappingBuilder consulta = get(urlPathEqualTo(RUTA_ORDENES));
        tesoreria.stubFor(consulta.willReturn(respuesta));
    }

    private static ResponseDefinitionBuilder json(int codigo, String cuerpo) {
        return aResponse().withStatus(codigo).withHeader("Content-Type", "application/json").withBody(cuerpo);
    }

    private static String base64(String texto) {
        return Base64.getEncoder().encodeToString(texto.getBytes(StandardCharsets.UTF_8));
    }
}
