package co.andina.tesoreria.web;

import co.andina.tesoreria.config.SimuladorProperties;
import co.andina.tesoreria.dominio.LimitadorTasa;
import co.andina.tesoreria.dominio.OrdenRegistrada;
import co.andina.tesoreria.dominio.ProgramadorRespuestas;
import co.andina.tesoreria.dominio.RepositorioOrdenes;
import co.andina.tesoreria.web.dto.OrdenCreadaResponse;
import co.andina.tesoreria.web.dto.OrdenResponse;
import co.andina.tesoreria.web.dto.SolicitudOrdenPagoRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

import java.time.Clock;
import java.util.Optional;

@RestController
@RequestMapping("/v2/ordenes-pago")
public class OrdenesPagoController {

    private static final int CREADA = 201;

    private final AutenticadorBearer autenticador;
    private final LimitadorTasa limitador;
    private final ProgramadorRespuestas programador;
    private final RepositorioOrdenes ordenes;
    private final SimuladorProperties propiedades;
    private final Clock clock;

    public OrdenesPagoController(AutenticadorBearer autenticador, LimitadorTasa limitador, ProgramadorRespuestas programador,
                                 RepositorioOrdenes ordenes, SimuladorProperties propiedades, Clock clock) {
        this.autenticador = autenticador;
        this.limitador = limitador;
        this.programador = programador;
        this.ordenes = ordenes;
        this.propiedades = propiedades;
        this.clock = clock;
    }

    @PostMapping
    public Mono<ResponseEntity<Object>> registrar(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String autorizacion,
            @RequestBody(required = false) Mono<SolicitudOrdenPagoRequest> cuerpo) {
        Optional<String> cliente = autenticador.cliente(autorizacion);
        if (cliente.isEmpty()) {
            return Mono.just(Respuestas.error(HttpStatus.UNAUTHORIZED, "invalid_token"));
        }
        if (!limitador.permitir(cliente.get())) {
            return Mono.just(Respuestas.limitada());
        }
        return cuerpo.filter(SolicitudOrdenPagoRequest::esValida)
                .flatMap(this::responderSegunProgramacion)
                .switchIfEmpty(Mono.fromSupplier(() -> Respuestas.error(HttpStatus.BAD_REQUEST, "invalid_request")));
    }

    @GetMapping
    public Mono<ResponseEntity<Object>> buscar(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String autorizacion,
            @RequestParam("referencia_externa") String referenciaExterna) {
        if (autenticador.cliente(autorizacion).isEmpty()) {
            return Mono.just(Respuestas.error(HttpStatus.UNAUTHORIZED, "invalid_token"));
        }
        return Mono.fromSupplier(() -> ResponseEntity.ok(
                ordenes.buscarPorReferencia(referenciaExterna).stream().map(OrdenResponse::de).toList()));
    }

    private Mono<ResponseEntity<Object>> responderSegunProgramacion(SolicitudOrdenPagoRequest solicitud) {
        return switch (programador.siguiente().orElse(CREADA)) {
            case 400 -> Mono.just(Respuestas.error(HttpStatus.BAD_REQUEST, "invalid_request"));
            case 401 -> Mono.just(Respuestas.error(HttpStatus.UNAUTHORIZED, "invalid_token"));
            case 429 -> Mono.just(Respuestas.limitada());
            case 503 -> Mono.just(Respuestas.error(HttpStatus.SERVICE_UNAVAILABLE, "unavailable"));
            case 504 -> Mono.delay(propiedades.espera504())
                    .map(listo -> registrarTrasTimeout(solicitud));
            default -> Mono.delay(propiedades.latencia())
                    .map(listo -> crear(solicitud));
        };
    }

    private ResponseEntity<Object> registrarTrasTimeout(SolicitudOrdenPagoRequest solicitud) {
        ordenes.registrar(solicitud.referenciaExterna(), solicitud.valor(),
                clock.instant().plus(propiedades.retrasoRegistroTras504()));
        return Respuestas.error(HttpStatus.GATEWAY_TIMEOUT, "gateway_timeout");
    }

    private ResponseEntity<Object> crear(SolicitudOrdenPagoRequest solicitud) {
        OrdenRegistrada orden = ordenes.registrar(solicitud.referenciaExterna(), solicitud.valor(), clock.instant());
        return ResponseEntity.status(HttpStatus.CREATED).body(new OrdenCreadaResponse(orden.ordenId(), orden.estado()));
    }
}
