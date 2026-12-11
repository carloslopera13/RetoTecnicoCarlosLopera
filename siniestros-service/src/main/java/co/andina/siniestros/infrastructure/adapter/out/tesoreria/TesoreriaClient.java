package co.andina.siniestros.infrastructure.adapter.out.tesoreria;

import co.andina.siniestros.application.port.out.OrdenTesoreria;
import co.andina.siniestros.application.port.out.ResultadoEnvio;
import co.andina.siniestros.application.port.out.SolicitudOrdenPago;
import co.andina.siniestros.application.port.out.TesoreriaPort;
import co.andina.siniestros.infrastructure.adapter.out.tesoreria.dto.OrdenCreadaTesoreriaResponse;
import co.andina.siniestros.infrastructure.adapter.out.tesoreria.dto.OrdenPagoTesoreriaRequest;
import co.andina.siniestros.infrastructure.adapter.out.tesoreria.dto.OrdenTesoreriaResponse;
import co.andina.siniestros.infrastructure.config.TesoreriaProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.List;
import java.util.regex.Pattern;

public class TesoreriaClient implements TesoreriaPort {

    static final String RUTA_ORDENES = "/v2/ordenes-pago";
    static final String PARAMETRO_REFERENCIA = "referencia_externa";
    static final String PREFIJO_CONCEPTO = "Indemnizacion siniestro ";
    static final Duration RETRY_AFTER_POR_DEFECTO = Duration.ofSeconds(1);
    private static final Pattern SEGUNDOS = Pattern.compile("^\\d{1,6}$");
    private static final Logger LOG = LoggerFactory.getLogger(TesoreriaClient.class);

    private final WebClient webClient;
    private final ProveedorTokenTesoreria tokens;
    private final Duration timeoutRespuesta;

    public TesoreriaClient(WebClient webClient, ProveedorTokenTesoreria tokens, TesoreriaProperties propiedades) {
        this.webClient = webClient;
        this.tokens = tokens;
        this.timeoutRespuesta = propiedades.timeoutRespuesta();
    }

    @Override
    public Mono<ResultadoEnvio> registrarOrden(SolicitudOrdenPago solicitud) {
        return tokens.token()
                .flatMap(token -> webClient.post()
                        .uri(RUTA_ORDENES)
                        .headers(cabeceras -> cabeceras.setBearerAuth(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .bodyValue(OrdenPagoTesoreriaRequest.de(solicitud, PREFIJO_CONCEPTO + solicitud.referenciaExterna()))
                        .exchangeToMono(this::interpretarEnvio)
                        .timeout(timeoutRespuesta))
                .onErrorResume(error -> Mono.just(incierta(solicitud.referenciaExterna(), error)));
    }

    @Override
    public Mono<List<OrdenTesoreria>> buscarPorReferencia(String referencia) {
        return tokens.token()
                .flatMap(token -> webClient.get()
                        .uri(uri -> uri.path(RUTA_ORDENES).queryParam(PARAMETRO_REFERENCIA, referencia).build())
                        .headers(cabeceras -> cabeceras.setBearerAuth(token))
                        .accept(MediaType.APPLICATION_JSON)
                        .exchangeToMono(this::interpretarConsulta)
                        .timeout(timeoutRespuesta));
    }

    private Mono<ResultadoEnvio> interpretarEnvio(ClientResponse respuesta) {
        int codigo = respuesta.statusCode().value();
        return switch (codigo) {
            case 201 -> respuesta.bodyToMono(OrdenCreadaTesoreriaResponse.class)
                    .<ResultadoEnvio>map(creada -> new ResultadoEnvio.Registrada(creada.ordenId()))
                    .defaultIfEmpty(new ResultadoEnvio.Incierta("Respuesta 201 sin cuerpo"));
            case 400 -> respuesta.releaseBody().thenReturn(new ResultadoEnvio.Rechazada("Solicitud rechazada por la tesoreria (HTTP 400)"));
            case 401 -> respuesta.releaseBody().then(Mono.fromRunnable(tokens::invalidar)).thenReturn(new ResultadoEnvio.NoAutorizada());
            case 429 -> respuesta.releaseBody().thenReturn(new ResultadoEnvio.Limitada(retryAfter(respuesta)));
            default -> respuesta.releaseBody().thenReturn(new ResultadoEnvio.Incierta("Respuesta de la tesoreria HTTP " + codigo));
        };
    }

    private Mono<List<OrdenTesoreria>> interpretarConsulta(ClientResponse respuesta) {
        int codigo = respuesta.statusCode().value();
        if (codigo == HttpStatus.OK.value()) {
            return respuesta.bodyToFlux(OrdenTesoreriaResponse.class).map(OrdenTesoreriaResponse::aPuerto).collectList();
        }
        if (codigo == HttpStatus.UNAUTHORIZED.value()) {
            tokens.invalidar();
        }
        return respuesta.releaseBody().then(Mono.error(new ConsultaTesoreriaException(codigo)));
    }

    private static Duration retryAfter(ClientResponse respuesta) {
        return respuesta.headers().header(HttpHeaders.RETRY_AFTER).stream()
                .findFirst()
                .filter(valor -> SEGUNDOS.matcher(valor).matches())
                .map(valor -> Duration.ofSeconds(Long.parseLong(valor)))
                .orElse(RETRY_AFTER_POR_DEFECTO);
    }

    private static ResultadoEnvio incierta(String referencia, Throwable error) {
        LOG.warn("Envio a la tesoreria de la referencia {} sin respuesta definitiva: {}", referencia, error.getClass().getSimpleName());
        return new ResultadoEnvio.Incierta("Sin respuesta definitiva de la tesoreria: " + error.getClass().getSimpleName());
    }
}
