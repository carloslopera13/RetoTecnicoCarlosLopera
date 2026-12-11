package co.andina.siniestros.application.usecase;

import co.andina.siniestros.application.port.in.EnviarOrdenesPagoUseCase;
import co.andina.siniestros.application.port.out.OrdenPagoRepositoryPort;
import co.andina.siniestros.application.port.out.OrdenTesoreria;
import co.andina.siniestros.application.port.out.ResultadoEnvio;
import co.andina.siniestros.application.port.out.SolicitudOrdenPago;
import co.andina.siniestros.application.port.out.TesoreriaPort;
import co.andina.siniestros.domain.model.EstadoPago;
import co.andina.siniestros.domain.model.OrdenPagoEnvio;
import co.andina.siniestros.domain.model.PoliticaEnvioPagos;
import reactor.core.publisher.Mono;
import reactor.util.Logger;
import reactor.util.Loggers;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

public class EnviarOrdenesPagoService implements EnviarOrdenesPagoUseCase {

    private static final Logger LOG = Loggers.getLogger(EnviarOrdenesPagoService.class);
    private static final String MOTIVO_NO_AUTORIZADA = "Token rechazado por la tesoreria (HTTP 401)";
    private static final String MOTIVO_LIMITADA = "Limite de tasa de la tesoreria (HTTP 429)";
    private static final String MOTIVO_VERIFICACION = "No se pudo verificar la orden en la tesoreria";
    private static final String MOTIVO_AGOTADA = "Intentos agotados sin registro en la tesoreria";

    private final OrdenPagoRepositoryPort ordenes;
    private final TesoreriaPort tesoreria;
    private final PoliticaEnvioPagos politica;
    private final Clock clock;

    public EnviarOrdenesPagoService(OrdenPagoRepositoryPort ordenes, TesoreriaPort tesoreria,
                                    PoliticaEnvioPagos politica, Clock clock) {
        this.ordenes = ordenes;
        this.tesoreria = tesoreria;
        this.politica = politica;
        this.clock = clock;
    }

    @Override
    public Mono<Void> despacharPendientes() {
        return Mono.fromSupplier(this::ahora)
                .flatMapMany(ahora -> ordenes.buscarPendientes(ahora, politica.lote()))
                .concatMap(orden -> procesar(orden).then(Mono.delay(politica.espaciado())))
                .then();
    }

    private Mono<Void> procesar(OrdenPagoEnvio orden) {
        int intento = orden.siguienteIntento();
        return ordenes.reclamar(orden, ahora().plus(politica.reclamoTras(intento)))
                .filter(Boolean::booleanValue)
                .flatMap(reclamada -> orden.tieneIntentosPrevios() ? verificarYEnviar(orden) : enviar(orden))
                .onErrorResume(error -> registrarFalloInesperado(orden, error));
    }

    private Mono<Void> verificarYEnviar(OrdenPagoEnvio orden) {
        return tesoreria.buscarPorReferencia(orden.orden().referenciaExterna())
                .onErrorResume(error -> reprogramar(orden, MOTIVO_VERIFICACION).then(Mono.<List<OrdenTesoreria>>empty()))
                .flatMap(encontradas -> encontradas.isEmpty() ? enviarSiQuedanIntentos(orden) : registrarExistente(orden, encontradas));
    }

    private Mono<Void> enviarSiQuedanIntentos(OrdenPagoEnvio orden) {
        if (politica.agotada(orden.intentos())) {
            LOG.warn("Orden de pago {} marcada FALLIDA tras agotar intentos", orden.id());
            return ordenes.finalizar(orden.id(), EstadoPago.FALLIDA, null, MOTIVO_AGOTADA);
        }
        return enviar(orden);
    }

    private Mono<Void> registrarExistente(OrdenPagoEnvio orden, List<OrdenTesoreria> encontradas) {
        if (encontradas.size() > 1) {
            LOG.warn("duplicado detectado en tesoreria para {}", orden.orden().referenciaExterna());
        }
        return ordenes.finalizar(orden.id(), EstadoPago.REGISTRADA, encontradas.getFirst().ordenId(), null);
    }

    private Mono<Void> enviar(OrdenPagoEnvio orden) {
        return tesoreria.registrarOrden(SolicitudOrdenPago.de(orden.orden()))
                .flatMap(resultado -> aplicar(orden, resultado));
    }

    private Mono<Void> aplicar(OrdenPagoEnvio orden, ResultadoEnvio resultado) {
        return switch (resultado) {
            case ResultadoEnvio.Registrada registrada ->
                    ordenes.finalizar(orden.id(), EstadoPago.REGISTRADA, registrada.ordenId(), null);
            case ResultadoEnvio.Rechazada rechazada ->
                    ordenes.finalizar(orden.id(), EstadoPago.RECHAZADA, null, rechazada.motivo());
            case ResultadoEnvio.NoAutorizada noAutorizada ->
                    ordenes.reprogramar(orden.id(), ahora(), MOTIVO_NO_AUTORIZADA);
            case ResultadoEnvio.Limitada limitada ->
                    ordenes.reprogramar(orden.id(), ahora().plus(limitada.retryAfter()), MOTIVO_LIMITADA);
            case ResultadoEnvio.Incierta incierta -> reprogramar(orden, incierta.motivo());
        };
    }

    private Mono<Void> reprogramar(OrdenPagoEnvio orden, String motivo) {
        LOG.warn("Orden de pago {} reprogramada tras resultado incierto: {}", orden.id(), motivo);
        return ordenes.reprogramar(orden.id(), ahora().plus(politica.esperaTras(orden.siguienteIntento())), motivo);
    }

    private Mono<Void> registrarFalloInesperado(OrdenPagoEnvio orden, Throwable error) {
        LOG.error("Fallo inesperado al despachar la orden de pago {}; se reintentara en el siguiente ciclo", orden.id(), error);
        return Mono.empty();
    }

    private LocalDateTime ahora() {
        return LocalDateTime.now(clock);
    }
}
