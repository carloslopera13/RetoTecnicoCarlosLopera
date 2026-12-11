package co.andina.siniestros.application.port.out;

import co.andina.siniestros.domain.model.EstadoPago;
import co.andina.siniestros.domain.model.OrdenPago;
import co.andina.siniestros.domain.model.OrdenPagoEnvio;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;

public interface OrdenPagoRepositoryPort {

    Mono<OrdenPago> registrar(OrdenPago ordenPago);

    Mono<OrdenPago> buscarPorSiniestro(String siniestroId);

    Flux<OrdenPagoEnvio> buscarPendientes(LocalDateTime ahora, int limite);

    Mono<Boolean> reclamar(OrdenPagoEnvio orden, LocalDateTime proximoIntento);

    Mono<Void> finalizar(long id, EstadoPago estado, String ordenIdTesoreria, String ultimoError);

    Mono<Void> reprogramar(long id, LocalDateTime proximoIntento, String ultimoError);
}
