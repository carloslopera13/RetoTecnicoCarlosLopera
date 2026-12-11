package co.andina.tesoreria;

import co.andina.tesoreria.config.SimuladorProperties;
import co.andina.tesoreria.web.dto.TokenResponse;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.reactive.function.BodyInserters;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "simulador.espera-504=200ms",
        "simulador.retraso-registro-tras-504=2s"})
@ExtendWith(OutputCaptureExtension.class)
class TesoreriaSimuladorTest {

    private static final String DOCUMENTO = "900123456";
    private static final String CUENTA = "05504821773019";

    @TestConfiguration
    static class RelojConfig {

        @Bean
        @Primary
        RelojAjustable relojAjustable() {
            return new RelojAjustable(Instant.parse("2026-11-28T15:00:00Z"));
        }
    }

    @LocalServerPort
    private int puerto;

    @Autowired
    private RelojAjustable reloj;

    @Autowired
    private SimuladorProperties propiedades;

    private WebTestClient cliente;

    @BeforeEach
    void configurar() {
        cliente = WebTestClient.bindToServer().baseUrl("http://localhost:" + puerto)
                .responseTimeout(Duration.ofSeconds(30)).build();
        reloj.avanzar(Duration.ofSeconds(5));
    }

    @Test
    void debeEmitirTokenBearerDeQuinceMinutos_cuandoLasCredencialesSonValidas() {
        var respuesta = pedirToken(propiedades.clientId(), propiedades.clientSecret(), "client_credentials");

        respuesta.expectStatus().isOk().expectBody()
                .jsonPath("$.access_token").isNotEmpty()
                .jsonPath("$.token_type").isEqualTo("Bearer")
                .jsonPath("$.expires_in").isEqualTo(900);
    }

    @Test
    void debeResponder401InvalidClient_cuandoElSecretoEsIncorrecto() {
        var respuesta = pedirToken(propiedades.clientId(), "otro-secreto", "client_credentials");

        respuesta.expectStatus().isUnauthorized().expectBody().json("{\"error\":\"invalid_client\"}");
    }

    @Test
    void debeResponder401InvalidClient_cuandoNoHayCredencialesBasic() {
        var respuesta = cliente.post().uri("/oauth/token").contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .header(HttpHeaders.AUTHORIZATION, "Basic no-es-base64!")
                .body(BodyInserters.fromFormData("grant_type", "client_credentials")).exchange();

        respuesta.expectStatus().isUnauthorized();
    }

    @Test
    void debeResponder400UnsupportedGrantType_cuandoElGrantNoEsClientCredentials() {
        var respuesta = pedirToken(propiedades.clientId(), propiedades.clientSecret(), "password");

        respuesta.expectStatus().isBadRequest().expectBody().json("{\"error\":\"unsupported_grant_type\"}");
    }

    @Test
    void debeResponder401_cuandoNoSeEnviaToken() {
        var respuesta = cliente.post().uri("/v2/ordenes-pago").contentType(MediaType.APPLICATION_JSON)
                .bodyValue(cuerpoOrden(referencia())).exchange();

        respuesta.expectStatus().isUnauthorized();
    }

    @Test
    void debeResponder401_cuandoElTokenNoExiste() {
        var respuesta = enviarOrden("token-desconocido", cuerpoOrden(referencia()));

        respuesta.expectStatus().isUnauthorized();
    }

    @Test
    void debeResponder401_cuandoElTokenVencio() {
        var token = token();
        reloj.avanzar(Duration.ofSeconds(901));

        var respuesta = enviarOrden(token, cuerpoOrden(referencia()));

        respuesta.expectStatus().isUnauthorized();
    }

    @Test
    void debeResponder401EnLaConsulta_cuandoNoHayToken() {
        var respuesta = cliente.get().uri("/v2/ordenes-pago?referencia_externa=S-26-0004").exchange();

        respuesta.expectStatus().isUnauthorized();
    }

    @Test
    void debeCrearOrdenConConsecutivo_cuandoLaSolicitudEsValida(CapturedOutput salida) {
        var referencia = referencia();

        var respuesta = enviarOrden(token(), cuerpoOrden(referencia));

        respuesta.expectStatus().isCreated().expectBody()
                .jsonPath("$.orden_id").value(id -> assertThat(id.toString()).matches("OP-\\d{7}"))
                .jsonPath("$.estado").isEqualTo("REGISTRADA");
        consultar(referencia).expectBody()
                .jsonPath("$.length()").isEqualTo(1)
                .jsonPath("$[0].referencia_externa").isEqualTo(referencia)
                .jsonPath("$[0].valor").isEqualTo(54900000)
                .jsonPath("$[0].estado").isEqualTo("REGISTRADA");
        assertThat(salida.getAll()).doesNotContain(DOCUMENTO, CUENTA);
    }

    @Test
    void debeIgnorarCabecerasNoDocumentadas_cuandoSeEnviaUnaOrden() {
        var respuesta = cliente.post().uri("/v2/ordenes-pago").contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token())
                .header("X-Request-Id", "abc-123")
                .header("X-Simular-Falla", "503")
                .bodyValue(cuerpoOrden(referencia())).exchange();

        respuesta.expectStatus().isCreated();
    }

    @Test
    void debeCrearDosOrdenes_cuandoSeEnviaDosVecesLaMismaReferencia() {
        var token = token();
        var referencia = referencia();

        enviarOrden(token, cuerpoOrden(referencia)).expectStatus().isCreated();
        enviarOrden(token, cuerpoOrden(referencia)).expectStatus().isCreated();

        consultar(referencia).expectBody().jsonPath("$.length()").isEqualTo(2);
    }

    @Test
    void debeResponderListaVacia_cuandoNoHayOrdenesConLaReferencia() {
        var respuesta = consultar(referencia());

        respuesta.expectBody().json("[]");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"referencia_externa\":\"S-1\",\"beneficiario\":{\"tipo_documento\":\"NIT\",\"numero_documento\":\"1\",\"nombre\":\"T\"},\"cuenta\":{\"banco\":\"B\",\"tipo\":\"AHORROS\",\"numero\":\"9\"},\"valor\":10}",
            "{\"referencia_externa\":\"S-1\",\"beneficiario\":{\"tipo_documento\":\"NIT\",\"numero_documento\":\"1\",\"nombre\":\"T\"},\"cuenta\":{\"banco\":\"B\",\"tipo\":\"AHORROS\",\"numero\":\"9\"},\"valor\":0,\"concepto\":\"c\"}",
            "{\"referencia_externa\":\"S-1\",\"beneficiario\":{\"tipo_documento\":\"NIT\",\"numero_documento\":\" \",\"nombre\":\"T\"},\"cuenta\":{\"banco\":\"B\",\"tipo\":\"AHORROS\",\"numero\":\"9\"},\"valor\":10,\"concepto\":\"c\"}",
            "{\"referencia_externa\":\"S-1\",\"beneficiario\":{\"tipo_documento\":\"NIT\",\"numero_documento\":\"1\",\"nombre\":\"T\"},\"cuenta\":{\"banco\":\"B\",\"tipo\":\"\",\"numero\":\"9\"},\"valor\":10,\"concepto\":\"c\"}",
            "{\"referencia_externa\":\"S-1\",\"beneficiario\":{\"tipo_documento\":\"NIT\",\"numero_documento\":\"1\",\"nombre\":\"T\"},\"valor\":10,\"concepto\":\"c\"}",
            "{\"referencia_externa\":\"S-1\",\"cuenta\":{\"banco\":\"B\",\"tipo\":\"AHORROS\",\"numero\":\"9\"},\"valor\":10,\"concepto\":\"c\"}",
            "{\"referencia_externa\":\" \",\"beneficiario\":{\"tipo_documento\":\"NIT\",\"numero_documento\":\"1\",\"nombre\":\"T\"},\"cuenta\":{\"banco\":\"B\",\"tipo\":\"AHORROS\",\"numero\":\"9\"},\"valor\":10,\"concepto\":\"c\"}"})
    void debeResponder400_cuandoFaltaUnCampoOElValorNoEsPositivo(String cuerpo) {
        var token = token();

        var respuesta = enviarOrden(token, cuerpo);

        respuesta.expectStatus().isBadRequest().expectBody().json("{\"error\":\"invalid_request\"}");
    }

    @Test
    void debeResponder400_cuandoNoHayCuerpo() {
        var respuesta = cliente.post().uri("/v2/ordenes-pago").header(HttpHeaders.AUTHORIZATION, "Bearer " + token())
                .contentType(MediaType.APPLICATION_JSON).exchange();

        respuesta.expectStatus().isBadRequest();
    }

    @Test
    void debeResponder429ConRetryAfter_cuandoSeSuperanVeinteSolicitudesPorSegundo() {
        var token = token();
        for (int i = 0; i < 20; i++) {
            enviarOrden(token, cuerpoOrden(referencia())).expectStatus().isCreated();
        }

        var respuesta = enviarOrden(token, cuerpoOrden(referencia()));

        respuesta.expectStatus().isEqualTo(429).expectHeader().valueEquals(HttpHeaders.RETRY_AFTER, "1");
    }

    @Test
    void debeResponder503SinCrearOrden_cuandoEstaProgramado() {
        var referencia = referencia();
        programar("[503]").expectStatus().isNoContent();

        var respuesta = enviarOrden(token(), cuerpoOrden(referencia));

        respuesta.expectStatus().isEqualTo(503);
        consultar(referencia).expectBody().json("[]");
    }

    @Test
    void debeResponderCodigosProgramadosEnOrden_cuandoSeProgramanVarios() {
        var token = token();
        programar("[400,401,429,201]").expectStatus().isNoContent();

        enviarOrden(token, cuerpoOrden(referencia())).expectStatus().isBadRequest();
        enviarOrden(token, cuerpoOrden(referencia())).expectStatus().isUnauthorized();
        enviarOrden(token, cuerpoOrden(referencia())).expectStatus().isEqualTo(429)
                .expectHeader().valueEquals(HttpHeaders.RETRY_AFTER, "1");
        var respuesta = enviarOrden(token, cuerpoOrden(referencia()));

        respuesta.expectStatus().isCreated();
    }

    @Test
    void debeResponder504YRegistrarLaOrdenDespues_cuandoEstaProgramado() {
        var token = token();
        var referencia = referencia();
        programar("[504]").expectStatus().isNoContent();

        var respuesta = enviarOrden(token, cuerpoOrden(referencia));

        respuesta.expectStatus().isEqualTo(504);
        consultar(referencia).expectBody().json("[]");
        reloj.avanzar(Duration.ofSeconds(2));
        consultar(referencia).expectBody().jsonPath("$.length()").isEqualTo(1);
    }

    @ParameterizedTest
    @ValueSource(strings = {"[302]", "[]", "[null]", "null"})
    void debeResponder400_cuandoSeProgramaUnCodigoNoSoportado(String codigos) {
        var respuesta = programar(codigos);

        respuesta.expectStatus().isBadRequest();
    }

    @Test
    void debeOcultarDatosSensibles_cuandoLosObjetosSeConviertenATexto() {
        var credenciales = new TokenResponse("valor-secreto", "Bearer", 900);

        var texto = credenciales + " " + propiedades;

        assertThat(texto).doesNotContain("valor-secreto", propiedades.clientSecret());
    }

    private WebTestClient.ResponseSpec pedirToken(String clienteId, String secreto, String grant) {
        return cliente.post().uri("/oauth/token")
                .headers(cabeceras -> cabeceras.setBasicAuth(clienteId, secreto))
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(BodyInserters.fromFormData("grant_type", grant))
                .exchange();
    }

    private String token() {
        return pedirToken(propiedades.clientId(), propiedades.clientSecret(), "client_credentials")
                .expectStatus().isOk()
                .expectBody(TokenRespuesta.class).returnResult().getResponseBody().accessToken();
    }

    private WebTestClient.ResponseSpec enviarOrden(String token, String cuerpo) {
        return cliente.post().uri("/v2/ordenes-pago").contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .bodyValue(cuerpo).exchange();
    }

    private WebTestClient.ResponseSpec consultar(String referencia) {
        return cliente.get().uri("/v2/ordenes-pago?referencia_externa={ref}", referencia)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token())
                .exchange()
                .expectStatus().isOk();
    }

    private WebTestClient.ResponseSpec programar(String codigos) {
        return cliente.post().uri("/simulador/proximas-respuestas").contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{\"respuestas\":" + codigos + "}").exchange();
    }

    private static String referencia() {
        return "S-" + UUID.randomUUID().toString().substring(0, 8);
    }

    private static String cuerpoOrden(String referencia) {
        return """
                {"referencia_externa":"%s",
                 "beneficiario":{"tipo_documento":"NIT","numero_documento":"%s","nombre":"Taller"},
                 "cuenta":{"banco":"Bancolombia","tipo":"AHORROS","numero":"%s"},
                 "valor":54900000,"concepto":"Indemnizacion"}""".formatted(referencia, DOCUMENTO, CUENTA);
    }

    record TokenRespuesta(@JsonProperty("access_token") String accessToken) {
    }
}
