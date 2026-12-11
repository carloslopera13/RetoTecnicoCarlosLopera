package co.andina.siniestros.integracion;

import co.andina.siniestros.application.port.out.CifradorDatosSensibles;
import co.andina.siniestros.application.port.out.OrdenPagoRepositoryPort;
import co.andina.siniestros.domain.exception.SiniestroYaLiquidadoException;
import co.andina.siniestros.domain.model.Beneficiario;
import co.andina.siniestros.domain.model.CuentaBancaria;
import co.andina.siniestros.domain.model.OrdenPago;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.time.Clock;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("local")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@ExtendWith(OutputCaptureExtension.class)
class SiniestrosIntegracionTest {

    private static final ZoneId BOGOTA = ZoneId.of("America/Bogota");
    private static final String DOCUMENTO_TALLER = "900123456";
    private static final String CUENTA_TALLER = "05504821773019";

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

    @Autowired
    private CifradorDatosSensibles cifrador;

    @Autowired
    private OrdenPagoRepositoryPort ordenesPago;

    private WebTestClient cliente;

    @BeforeEach
    void configurar() {
        cliente = WebTestClient.bindToServer().baseUrl("http://localhost:" + puerto).build();
    }

    @Test
    @Order(1)
    void debeDevolverLosSiniestrosDeLaFlotaEnLaVentanaPorDefecto_cuandoNoHayFiltros() {
        var respuesta = cliente.get().uri("/polizas/FL-200455/siniestros").exchange();

        respuesta.expectStatus().isOk().expectBody().json("""
                {"poliza":"FL-200455","desde":"2026-08-22","hasta":"2026-11-20","pagina":0,"tamano":100,"hay_mas":false,
                 "siniestros":[
                  {"id":"S-26-0005","placa":"TSZ655","fecha_ocurrencia":"2026-10-30","cobertura":"PPD","valor_a_pagar":null,"estado":"avisado"},
                  {"id":"S-26-0004","placa":"TSZ640","fecha_ocurrencia":"2026-10-29","cobertura":"PPD","valor_a_pagar":null,"estado":"avisado"}]}""", true);
    }

    @Test
    @Order(2)
    void debeDevolverAvisadosYLiquidados_cuandoSeConsultaElAnioCompleto() {
        var respuesta = cliente.get().uri("/polizas/AU-100231/siniestros?desde=2026-01-01&hasta=2026-12-31").exchange();

        respuesta.expectStatus().isOk().expectBody().json("""
                {"poliza":"AU-100231","desde":"2026-01-01","hasta":"2026-12-31","pagina":0,"tamano":100,"hay_mas":false,
                 "siniestros":[
                  {"id":"S-26-0008","placa":"KLM482","fecha_ocurrencia":"2026-11-16","cobertura":"PPD","valor_a_pagar":null,"estado":"avisado"},
                  {"id":"S-26-0001","placa":"KLM482","fecha_ocurrencia":"2026-03-14","cobertura":"PPD","valor_a_pagar":8049095,"estado":"liquidado"}]}""", true);
    }

    @Test
    @Order(3)
    void debePaginar_cuandoElTamanoEsMenorQueLosResultados() {
        var respuesta = cliente.get().uri("/polizas/AU-100231/siniestros?desde=2026-01-01&hasta=2026-12-31&pagina=1&tamano=1")
                .exchange();

        respuesta.expectStatus().isOk().expectBody()
                .jsonPath("$.hay_mas").isEqualTo(false)
                .jsonPath("$.siniestros.length()").isEqualTo(1)
                .jsonPath("$.siniestros[0].id").isEqualTo("S-26-0001");
    }

    @Test
    @Order(4)
    void debeResponder404_cuandoLaPolizaNoExiste() {
        var respuesta = cliente.get().uri("/polizas/XX-000000/siniestros").exchange();

        respuesta.expectStatus().isNotFound();
    }

    @Test
    @Order(5)
    void debeRegistrarElSiniestroConElSiguienteConsecutivo_cuandoElVehiculoTieneCobertura() {
        var respuesta = avisar("KLM482", "2026-11-20");

        respuesta.expectStatus().isCreated().expectBody().json("{\"id\":\"S-26-0009\",\"estado\":\"avisado\"}", true);
    }

    @Test
    @Order(6)
    void debeResponder422_cuandoLaOcurrenciaEsAnteriorALaVigencia() {
        var respuesta = avisar("JWP307", "2026-08-18");

        respuesta.expectStatus().isEqualTo(422);
    }

    @Test
    @Order(7)
    void debeResponder422_cuandoLaPlacaNoExiste() {
        var respuesta = avisar("ZZZ999", "2026-11-20");

        respuesta.expectStatus().isEqualTo(422);
    }

    @Test
    @Order(8)
    void debeResponder400_cuandoLaOcurrenciaEsFutura() {
        var respuesta = avisar("KLM482", "2026-11-21");

        respuesta.expectStatus().isBadRequest();
    }

    @Test
    @Order(9)
    void debeResponder422_cuandoEsPerdidaTotalYElBeneficiarioNoEsElTomador() {
        var respuesta = liquidar("S-26-0005", "NIT", DOCUMENTO_TALLER);

        respuesta.expectStatus().isEqualTo(422);
    }

    @Test
    @Order(10)
    void debeLiquidarComoPerdidaTotal_cuandoElBeneficiarioEsElTomador() {
        var respuesta = liquidar("S-26-0005", "NIT", "900481226");

        respuesta.expectStatus().isOk().expectBody()
                .jsonPath("$.cobertura_aplicada").isEqualTo("PTD")
                .jsonPath("$.deducible").isEqualTo(18670000)
                .jsonPath("$.valor_a_pagar").isEqualTo(168030000)
                .jsonPath("$.estado_pago").isEqualTo("PENDIENTE");
    }

    @Test
    @Order(11)
    void debeResponder422SinCambiarElEstado_cuandoElSiniestroNoTieneCobertura() {
        var respuesta = liquidar("S-26-0003", "NIT", DOCUMENTO_TALLER);

        respuesta.expectStatus().isEqualTo(422);
        StepVerifier.create(estadoSiniestro("S-26-0003")).expectNext("avisado").verifyComplete();
        StepVerifier.create(ordenesDe("S-26-0003")).expectNext(0L).verifyComplete();
    }

    @Test
    @Order(12)
    void debeResponderNoAplicaSinOrden_cuandoElValorAPagarEsCero() {
        var respuesta = liquidar("S-26-0008", "NIT", DOCUMENTO_TALLER);

        respuesta.expectStatus().isOk().expectBody()
                .jsonPath("$.cobertura_aplicada").isEqualTo("PPD")
                .jsonPath("$.deducible").isEqualTo(1750905)
                .jsonPath("$.valor_a_pagar").isEqualTo(0)
                .jsonPath("$.estado_pago").isEqualTo("NO_APLICA");
        StepVerifier.create(ordenesDe("S-26-0008")).expectNext(0L).verifyComplete();
    }

    @Test
    @Order(13)
    void debeGuardarDocumentoYCuentaCifrados_cuandoSeLiquidaConOrdenDePago(CapturedOutput salida) {
        var respuesta = liquidar("S-26-0004", "NIT", DOCUMENTO_TALLER);

        respuesta.expectStatus().isOk().expectBody()
                .jsonPath("$.valor_a_pagar").isEqualTo(54900000)
                .jsonPath("$.estado_pago").isEqualTo("PENDIENTE")
                .jsonPath("$.beneficiario.numero_documento").isEqualTo("*****3456")
                .jsonPath("$.cuenta.numero").isEqualTo("**********3019");
        StepVerifier.create(filaOrden("S-26-0004"))
                .assertNext(fila -> {
                    assertThat(fila.values()).allSatisfy(valor -> assertThat(String.valueOf(valor))
                            .doesNotContain(DOCUMENTO_TALLER, CUENTA_TALLER));
                    assertThat(cifrador.descifrar((String) fila.get("BENEFICIARIO_DOCUMENTO_CIFRADO"))).isEqualTo(DOCUMENTO_TALLER);
                    assertThat(cifrador.descifrar((String) fila.get("CUENTA_NUMERO_CIFRADO"))).isEqualTo(CUENTA_TALLER);
                    assertThat(fila.get("ESTADO")).isEqualTo("PENDIENTE");
                    assertThat(fila.get("REFERENCIA_EXTERNA")).isEqualTo("S-26-0004");
                })
                .verifyComplete();
        assertThat(salida.getAll()).doesNotContain(DOCUMENTO_TALLER, CUENTA_TALLER);
    }

    @Test
    @Order(14)
    void debeResponder409_cuandoSeLiquidaPorSegundaVez() {
        var respuesta = liquidar("S-26-0004", "NIT", DOCUMENTO_TALLER);

        respuesta.expectStatus().isEqualTo(409);
        StepVerifier.create(ordenesDe("S-26-0004")).expectNext(1L).verifyComplete();
    }

    @Test
    @Order(15)
    void debeResponder409_cuandoElSiniestroVinoLiquidadoEnLaCargaInicial() {
        var respuesta = liquidar("S-26-0001", "NIT", DOCUMENTO_TALLER);

        respuesta.expectStatus().isEqualTo(409);
    }

    @Test
    @Order(16)
    void debeResponder404_cuandoElSiniestroNoExiste() {
        var respuesta = liquidar("S-26-9999", "NIT", DOCUMENTO_TALLER);

        respuesta.expectStatus().isNotFound();
    }

    @Test
    @Order(17)
    void debeEmitirYaLiquidado_cuandoLaRestriccionUnicaRechazaUnaSegundaOrden() {
        var orden = OrdenPago.pendiente("S-26-0004", 54_900_000L, new Beneficiario("NIT", DOCUMENTO_TALLER, "Taller"),
                new CuentaBancaria("Bancolombia", "AHORROS", CUENTA_TALLER));

        var resultado = ordenesPago.registrar(orden);

        StepVerifier.create(resultado).expectError(SiniestroYaLiquidadoException.class).verify();
        StepVerifier.create(ordenesDe("S-26-0004")).expectNext(1L).verifyComplete();
    }

    private WebTestClient.ResponseSpec avisar(String placa, String fechaOcurrencia) {
        var cuerpo = """
                {"placa":"%s","fecha_ocurrencia":"%s","cobertura_reportada":"PPD",
                 "valor_estimado_reparacion":2500000,"descripcion":"Golpe en puerta trasera"}""".formatted(placa, fechaOcurrencia);
        return cliente.post().uri("/siniestros").header("X-Request-Id", UUID.randomUUID().toString()).contentType(MediaType.APPLICATION_JSON).bodyValue(cuerpo).exchange();
    }

    private WebTestClient.ResponseSpec liquidar(String id, String tipoDocumento, String documento) {
        var cuerpo = """
                {"beneficiario":{"tipo_documento":"%s","numero_documento":"%s","nombre":"Beneficiario"},
                 "cuenta":{"banco":"Bancolombia","tipo":"AHORROS","numero":"%s"}}""".formatted(tipoDocumento, documento, CUENTA_TALLER);
        return cliente.post().uri("/siniestros/{id}/liquidacion", id).header("X-Request-Id", UUID.randomUUID().toString()).contentType(MediaType.APPLICATION_JSON)
                .bodyValue(cuerpo).exchange();
    }

    private Mono<String> estadoSiniestro(String id) {
        return clienteBd.sql("SELECT estado FROM siniestro WHERE id = :id").bind("id", id)
                .map(fila -> fila.get("estado", String.class)).one();
    }

    private Mono<Long> ordenesDe(String id) {
        return clienteBd.sql("SELECT COUNT(*) AS total FROM orden_pago WHERE siniestro_id = :id").bind("id", id)
                .map(fila -> fila.get("total", Long.class)).one();
    }

    private Mono<Map<String, Object>> filaOrden(String id) {
        return clienteBd.sql("SELECT * FROM orden_pago WHERE siniestro_id = :id").bind("id", id).fetch().one();
    }
}
