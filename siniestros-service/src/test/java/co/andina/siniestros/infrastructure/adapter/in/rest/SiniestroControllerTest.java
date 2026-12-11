package co.andina.siniestros.infrastructure.adapter.in.rest;

import co.andina.siniestros.application.port.in.LiquidarSiniestroUseCase;
import co.andina.siniestros.application.port.in.RegistrarSiniestroUseCase;
import co.andina.siniestros.application.port.in.SolicitudLiquidacion;
import co.andina.siniestros.domain.exception.BeneficiarioNoCorrespondeException;
import co.andina.siniestros.domain.exception.ClaveIdempotenciaEnUsoException;
import co.andina.siniestros.domain.exception.FechaOcurrenciaFuturaException;
import co.andina.siniestros.domain.exception.SiniestroNoEncontradoException;
import co.andina.siniestros.domain.exception.SiniestroSinCoberturaException;
import co.andina.siniestros.domain.exception.SiniestroYaLiquidadoException;
import co.andina.siniestros.domain.exception.VehiculoNoAseguradoException;
import co.andina.siniestros.domain.model.AvisoSiniestro;
import co.andina.siniestros.domain.model.Beneficiario;
import co.andina.siniestros.domain.model.Cobertura;
import co.andina.siniestros.domain.model.CuentaBancaria;
import co.andina.siniestros.domain.model.EstadoPago;
import co.andina.siniestros.domain.model.Liquidacion;
import co.andina.siniestros.domain.model.ResultadoLiquidacion;
import co.andina.siniestros.domain.model.Siniestro;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webflux.test.autoconfigure.WebFluxTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@WebFluxTest(SiniestroController.class)
class SiniestroControllerTest {

    private static final String REQUEST_ID = "portal-asesores-0001";
    private static final String AVISO_VALIDO = """
            {"placa":"KLM482","fecha_ocurrencia":"2026-11-20","cobertura_reportada":"PPD",
             "valor_estimado_reparacion":2500000,"descripcion":"Golpe en puerta trasera"}""";
    private static final String LIQUIDACION_VALIDA = """
            {"beneficiario":{"tipo_documento":"NIT","numero_documento":"900123456","nombre":"Taller Diesel Andino S.A.S."},
             "cuenta":{"banco":"Bancolombia","tipo":"AHORROS","numero":"05504821773019"}}""";
    private static final Beneficiario TALLER = new Beneficiario("NIT", "900123456", "Taller Diesel Andino S.A.S.");
    private static final CuentaBancaria CUENTA = new CuentaBancaria("Bancolombia", "AHORROS", "05504821773019");

    @Autowired
    private WebTestClient cliente;

    @MockitoBean
    private RegistrarSiniestroUseCase registrarSiniestro;

    @MockitoBean
    private LiquidarSiniestroUseCase liquidarSiniestro;

    @Test
    void debeResponder201ConIdYEstado_cuandoElAvisoEsValido() {
        var siniestro = Siniestro.avisar("S-26-0009",
                new AvisoSiniestro("KLM482", LocalDate.of(2026, 11, 20), Cobertura.PPD, 2_500_000L, "Golpe"),
                "AU-100231", LocalDate.of(2026, 11, 20));
        when(registrarSiniestro.registrar(any(), any())).thenReturn(Mono.just(siniestro));

        var respuesta = cliente.post().uri("/siniestros").header("X-Request-Id", REQUEST_ID).contentType(MediaType.APPLICATION_JSON)
                .bodyValue(AVISO_VALIDO).exchange();

        respuesta.expectStatus().isCreated()
                .expectBody().json("{\"id\":\"S-26-0009\",\"estado\":\"avisado\"}", true);
        verify(registrarSiniestro).registrar(REQUEST_ID, new AvisoSiniestro("KLM482", LocalDate.of(2026, 11, 20), Cobertura.PPD,
                2_500_000L, "Golpe en puerta trasera"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"placa\":\"klm482\",\"fecha_ocurrencia\":\"2026-11-20\",\"cobertura_reportada\":\"PPD\",\"valor_estimado_reparacion\":1,\"descripcion\":\"x\"}",
            "{\"placa\":\"KLM482\",\"cobertura_reportada\":\"PPD\",\"valor_estimado_reparacion\":1,\"descripcion\":\"x\"}",
            "{\"placa\":\"KLM482\",\"fecha_ocurrencia\":\"2026-11-20\",\"cobertura_reportada\":\"XYZ\",\"valor_estimado_reparacion\":1,\"descripcion\":\"x\"}",
            "{\"placa\":\"KLM482\",\"fecha_ocurrencia\":\"2026-11-20\",\"cobertura_reportada\":\"PPD\",\"valor_estimado_reparacion\":0,\"descripcion\":\"x\"}",
            "{\"placa\":\"KLM482\",\"fecha_ocurrencia\":\"2026-11-20\",\"cobertura_reportada\":\"PPD\",\"valor_estimado_reparacion\":1,\"descripcion\":\" \"}",
            "{\"placa\":\"KLM482\",\"fecha_ocurrencia\":\"2026-11-20\",\"cobertura_reportada\":\"PPD\",\"descripcion\":\"x\"}"})
    void debeResponder400ConCamposInvalidos_cuandoElAvisoNoCumpleLaValidacion(String cuerpo) {
        var respuesta = cliente.post().uri("/siniestros").header("X-Request-Id", REQUEST_ID).contentType(MediaType.APPLICATION_JSON)
                .bodyValue(cuerpo).exchange();

        respuesta.expectStatus().isBadRequest()
                .expectBody().jsonPath("$.status").isEqualTo(400).jsonPath("$.errores[0].campo").exists();
        verifyNoInteractions(registrarSiniestro);
    }

    @Test
    void debeNombrarElCampoEnSnakeCase_cuandoFallaLaValidacion() {
        var cuerpo = "{\"placa\":\"KLM482\",\"fecha_ocurrencia\":\"2026-11-20\",\"cobertura_reportada\":\"PPD\",\"descripcion\":\"x\"}";

        var respuesta = cliente.post().uri("/siniestros").header("X-Request-Id", REQUEST_ID).contentType(MediaType.APPLICATION_JSON)
                .bodyValue(cuerpo).exchange();

        respuesta.expectStatus().isBadRequest()
                .expectBody().jsonPath("$.errores[0].campo").isEqualTo("valor_estimado_reparacion");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"placa\":",
            "{\"placa\":\"KLM482\",\"fecha_ocurrencia\":\"20-11-2026\",\"cobertura_reportada\":\"PPD\",\"valor_estimado_reparacion\":1,\"descripcion\":\"x\"}",
            "{\"placa\":\"KLM482\",\"fecha_ocurrencia\":\"2026-11-20\",\"cobertura_reportada\":\"PPD\",\"valor_estimado_reparacion\":2500000.5,\"descripcion\":\"x\"}"})
    void debeResponder400_cuandoElCuerpoEsIlegible(String cuerpo) {
        var respuesta = cliente.post().uri("/siniestros").header("X-Request-Id", REQUEST_ID).contentType(MediaType.APPLICATION_JSON)
                .bodyValue(cuerpo).exchange();

        respuesta.expectStatus().isBadRequest()
                .expectBody().jsonPath("$.detail").isEqualTo("La solicitud no se pudo interpretar");
    }

    @Test
    void debeResponder400_cuandoLaFechaDeOcurrenciaEsFutura() {
        when(registrarSiniestro.registrar(any(), any())).thenReturn(Mono.error(new FechaOcurrenciaFuturaException()));

        var respuesta = cliente.post().uri("/siniestros").header("X-Request-Id", REQUEST_ID).contentType(MediaType.APPLICATION_JSON)
                .bodyValue(AVISO_VALIDO).exchange();

        respuesta.expectStatus().isBadRequest();
    }

    @Test
    void debeResponder422_cuandoElVehiculoNoTieneCobertura() {
        when(registrarSiniestro.registrar(any(), any()))
                .thenReturn(Mono.error(new SiniestroSinCoberturaException(LocalDate.of(2026, 8, 18))));

        var respuesta = cliente.post().uri("/siniestros").header("X-Request-Id", REQUEST_ID).contentType(MediaType.APPLICATION_JSON)
                .bodyValue(AVISO_VALIDO).exchange();

        respuesta.expectStatus().isEqualTo(422)
                .expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .expectBody().jsonPath("$.detail").value(detalle -> assertThat(detalle.toString()).contains("2026-08-18"));
    }

    @Test
    void debeResponder422_cuandoLaPlacaNoEstaAsegurada() {
        when(registrarSiniestro.registrar(any(), any())).thenReturn(Mono.error(new VehiculoNoAseguradoException("ZZZ999")));

        var respuesta = cliente.post().uri("/siniestros").header("X-Request-Id", REQUEST_ID).contentType(MediaType.APPLICATION_JSON)
                .bodyValue(AVISO_VALIDO).exchange();

        respuesta.expectStatus().isEqualTo(422);
    }

    @Test
    void debeResponder500Generico_cuandoOcurreUnErrorInesperado() {
        when(registrarSiniestro.registrar(any(), any())).thenReturn(Mono.error(new IllegalStateException("detalle interno")));

        var respuesta = cliente.post().uri("/siniestros").header("X-Request-Id", REQUEST_ID).contentType(MediaType.APPLICATION_JSON)
                .bodyValue(AVISO_VALIDO).exchange();

        respuesta.expectStatus().isEqualTo(500)
                .expectBody()
                .jsonPath("$.detail").isEqualTo("Ocurrió un error interno; intente más tarde")
                .jsonPath("$.trace").doesNotExist();
    }

    @Test
    void debeResponder405_cuandoElMetodoNoEstaSoportado() {
        var respuesta = cliente.put().uri("/siniestros").contentType(MediaType.APPLICATION_JSON)
                .bodyValue(AVISO_VALIDO).exchange();

        respuesta.expectStatus().isEqualTo(405);
    }

    @Test
    void debeResponder200ConDatosEnmascarados_cuandoLaLiquidacionEsExitosa() {
        var resultado = new ResultadoLiquidacion("S-26-0004", new Liquidacion(Cobertura.PPD, 6_100_000L, 54_900_000L),
                EstadoPago.PENDIENTE, null, TALLER, CUENTA);
        when(liquidarSiniestro.liquidar(new SolicitudLiquidacion(REQUEST_ID, "S-26-0004", TALLER, CUENTA))).thenReturn(Mono.just(resultado));

        var respuesta = cliente.post().uri("/siniestros/S-26-0004/liquidacion").header("X-Request-Id", REQUEST_ID).contentType(MediaType.APPLICATION_JSON)
                .bodyValue(LIQUIDACION_VALIDA).exchange();

        respuesta.expectStatus().isOk().expectBody().json("""
                {"siniestro_id":"S-26-0004","cobertura_aplicada":"PPD","deducible":6100000,"valor_a_pagar":54900000,
                 "estado_pago":"PENDIENTE","orden_id":null,
                 "beneficiario":{"tipo_documento":"NIT","numero_documento":"*****3456","nombre":"Taller Diesel Andino S.A.S."},
                 "cuenta":{"banco":"Bancolombia","tipo":"AHORROS","numero":"**********3019"}}""", true);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"cuenta\":{\"banco\":\"B\",\"tipo\":\"AHORROS\",\"numero\":\"123456\"}}",
            "{\"beneficiario\":{\"tipo_documento\":\"NIT\",\"numero_documento\":\"900123456\",\"nombre\":\"T\"}}",
            "{\"beneficiario\":{\"tipo_documento\":\"XX\",\"numero_documento\":\"900123456\",\"nombre\":\"T\"},\"cuenta\":{\"banco\":\"B\",\"tipo\":\"AHORROS\",\"numero\":\"123456\"}}",
            "{\"beneficiario\":{\"tipo_documento\":\"NIT\",\"numero_documento\":\"12a\",\"nombre\":\"T\"},\"cuenta\":{\"banco\":\"B\",\"tipo\":\"AHORROS\",\"numero\":\"123456\"}}",
            "{\"beneficiario\":{\"tipo_documento\":\"NIT\",\"numero_documento\":\"900123456\",\"nombre\":\"\"},\"cuenta\":{\"banco\":\"B\",\"tipo\":\"AHORROS\",\"numero\":\"123456\"}}",
            "{\"beneficiario\":{\"tipo_documento\":\"NIT\",\"numero_documento\":\"900123456\",\"nombre\":\"T\"},\"cuenta\":{\"banco\":\"\",\"tipo\":\"AHORROS\",\"numero\":\"123456\"}}",
            "{\"beneficiario\":{\"tipo_documento\":\"NIT\",\"numero_documento\":\"900123456\",\"nombre\":\"T\"},\"cuenta\":{\"banco\":\"B\",\"tipo\":\"VISTA\",\"numero\":\"123456\"}}",
            "{\"beneficiario\":{\"tipo_documento\":\"NIT\",\"numero_documento\":\"900123456\",\"nombre\":\"T\"},\"cuenta\":{\"banco\":\"B\",\"tipo\":\"AHORROS\",\"numero\":\"123\"}}"})
    void debeResponder400SinEcoDeDatos_cuandoLaLiquidacionNoCumpleLaValidacion(String cuerpo) {
        var respuesta = cliente.post().uri("/siniestros/S-26-0004/liquidacion").header("X-Request-Id", REQUEST_ID).contentType(MediaType.APPLICATION_JSON)
                .bodyValue(cuerpo).exchange();

        respuesta.expectStatus().isBadRequest()
                .expectBody(String.class).value(texto -> assertThat(texto).contains("errores").doesNotContain("900123456"));
        verifyNoInteractions(liquidarSiniestro);
    }

    @Test
    void debeIndicarLaRutaDelCampoEnSnakeCase_cuandoElCuerpoDeLaLiquidacionEsInvalido() {
        var cuerpo = """
                {"beneficiario":{"tipo_documento":"NIT","numero_documento":"12a","nombre":"T"}}""";

        var respuesta = cliente.post().uri("/siniestros/S-26-0004/liquidacion").header("X-Request-Id", REQUEST_ID).contentType(MediaType.APPLICATION_JSON)
                .bodyValue(cuerpo).exchange();

        respuesta.expectStatus().isBadRequest().expectBody()
                .jsonPath("$.errores[?(@.campo == 'beneficiario.numero_documento')]").exists()
                .jsonPath("$.errores[?(@.campo == 'cuenta')]").exists()
                .jsonPath("$.errores[?(@.campo == 'request')]").doesNotExist();
    }

    @Test
    void debeResponder413_cuandoElCuerpoSuperaSesentaYCuatroKilobytes() {
        var cuerpo = AVISO_VALIDO.replace("Golpe en puerta trasera", "x".repeat(70 * 1024));

        var respuesta = cliente.post().uri("/siniestros").header("X-Request-Id", REQUEST_ID).contentType(MediaType.APPLICATION_JSON)
                .bodyValue(cuerpo).exchange();

        respuesta.expectStatus().isEqualTo(413);
        verifyNoInteractions(registrarSiniestro);
    }

    @Test
    void debeResponder400_cuandoElIdDeRutaNoTieneElFormato() {
        var respuesta = cliente.post().uri("/siniestros/ABC/liquidacion").header("X-Request-Id", REQUEST_ID).contentType(MediaType.APPLICATION_JSON)
                .bodyValue(LIQUIDACION_VALIDA).exchange();

        respuesta.expectStatus().isBadRequest()
                .expectBody().jsonPath("$.errores[0].campo").isEqualTo("id");
        verifyNoInteractions(liquidarSiniestro);
    }

    @Test
    void debeResponder404_cuandoElSiniestroNoExiste() {
        when(liquidarSiniestro.liquidar(any())).thenReturn(Mono.error(new SiniestroNoEncontradoException("S-26-9999")));

        var respuesta = cliente.post().uri("/siniestros/S-26-9999/liquidacion").header("X-Request-Id", REQUEST_ID).contentType(MediaType.APPLICATION_JSON)
                .bodyValue(LIQUIDACION_VALIDA).exchange();

        respuesta.expectStatus().isNotFound();
    }

    @Test
    void debeResponder409_cuandoElSiniestroYaFueLiquidado() {
        when(liquidarSiniestro.liquidar(any())).thenReturn(Mono.error(new SiniestroYaLiquidadoException("S-26-0001")));

        var respuesta = cliente.post().uri("/siniestros/S-26-0001/liquidacion").header("X-Request-Id", REQUEST_ID).contentType(MediaType.APPLICATION_JSON)
                .bodyValue(LIQUIDACION_VALIDA).exchange();

        respuesta.expectStatus().isEqualTo(409);
    }

    @Test
    void debeResponder422SinDatosDelBeneficiario_cuandoElBeneficiarioNoEsElTomador() {
        when(liquidarSiniestro.liquidar(any())).thenReturn(Mono.error(new BeneficiarioNoCorrespondeException()));

        var respuesta = cliente.post().uri("/siniestros/S-26-0005/liquidacion").header("X-Request-Id", REQUEST_ID).contentType(MediaType.APPLICATION_JSON)
                .bodyValue(LIQUIDACION_VALIDA).exchange();

        respuesta.expectStatus().isEqualTo(422)
                .expectBody(String.class).value(texto -> assertThat(texto).doesNotContain("900123456", "05504821773019"));
    }

    @Test
    void debeOcultarDocumentoYCuenta_cuandoLosDtoDeEntradaSeConviertenATexto() {
        var beneficiario = new co.andina.siniestros.infrastructure.adapter.in.rest.dto.BeneficiarioRequest("NIT", "900123456", "Taller");
        var cuenta = new co.andina.siniestros.infrastructure.adapter.in.rest.dto.CuentaRequest("Bancolombia", "AHORROS", "05504821773019");

        var texto = beneficiario + " " + cuenta;

        assertThat(texto).contains("Taller", "Bancolombia").doesNotContain("900123456", "05504821773019");
    }

    @ParameterizedTest
    @ValueSource(strings = {"/siniestros", "/siniestros/S-26-0004/liquidacion"})
    void debeResponder400_cuandoFaltaLaCabeceraXRequestId(String ruta) {
        var cuerpo = ruta.endsWith("liquidacion") ? LIQUIDACION_VALIDA : AVISO_VALIDO;

        var respuesta = cliente.post().uri(ruta).contentType(MediaType.APPLICATION_JSON).bodyValue(cuerpo).exchange();

        respuesta.expectStatus().isBadRequest();
        verifyNoInteractions(registrarSiniestro, liquidarSiniestro);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa",
            "id con espacios",
            "id_con_guion_bajo"})
    void debeResponder400ConElCampo_cuandoLaCabeceraXRequestIdEsInvalida(String requestId) {
        var respuesta = cliente.post().uri("/siniestros/S-26-0004/liquidacion").header("X-Request-Id", requestId)
                .contentType(MediaType.APPLICATION_JSON).bodyValue(LIQUIDACION_VALIDA).exchange();

        respuesta.expectStatus().isBadRequest().expectBody().jsonPath("$.errores[0].campo").isEqualTo("request_id");
        verifyNoInteractions(liquidarSiniestro);
    }

    @Test
    void debeAceptarLaCabecera_cuandoTieneSesentaYCuatroCaracteres() {
        var requestId = "a".repeat(64);
        var siniestro = Siniestro.avisar("S-26-0009",
                new AvisoSiniestro("KLM482", LocalDate.of(2026, 11, 20), Cobertura.PPD, 2_500_000L, "Golpe"),
                "AU-100231", LocalDate.of(2026, 11, 20));
        when(registrarSiniestro.registrar(any(), any())).thenReturn(Mono.just(siniestro));

        var respuesta = cliente.post().uri("/siniestros").header("X-Request-Id", requestId)
                .contentType(MediaType.APPLICATION_JSON).bodyValue(AVISO_VALIDO).exchange();

        respuesta.expectStatus().isCreated();
    }

    @Test
    void debeResponder409_cuandoLaXRequestIdSeUsoEnOtraOperacion() {
        when(liquidarSiniestro.liquidar(any())).thenReturn(Mono.error(new ClaveIdempotenciaEnUsoException()));

        var respuesta = cliente.post().uri("/siniestros/S-26-0004/liquidacion").header("X-Request-Id", REQUEST_ID)
                .contentType(MediaType.APPLICATION_JSON).bodyValue(LIQUIDACION_VALIDA).exchange();

        respuesta.expectStatus().isEqualTo(409);
    }
}
