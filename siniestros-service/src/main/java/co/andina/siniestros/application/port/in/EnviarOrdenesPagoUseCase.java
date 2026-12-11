package co.andina.siniestros.application.port.in;

import reactor.core.publisher.Mono;

public interface EnviarOrdenesPagoUseCase {

    Mono<Void> despacharPendientes();
}
